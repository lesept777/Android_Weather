#!/usr/bin/env python3
"""Convertit des SVG simples (path, circle, rect..., dégradés linéaires/radiaux, translate/rotate/scale)
en VectorDrawable Android, et produit aussi un SVG « aplati » pour contrôler visuellement le résultat."""
import re, sys, xml.etree.ElementTree as ET

def local(tag): return tag.rsplit('}', 1)[-1]

NAMED = {'white': '#FFFFFF', 'black': '#000000'}
def norm_color(c):
    c = c.strip()
    if c in ('none', 'transparent'): return None
    if c == 'currentColor': return '#000000'
    if c.lower() in NAMED: return NAMED[c.lower()]
    m = re.fullmatch(r'#([0-9a-fA-F]{3})', c)
    if m: return '#' + ''.join(ch * 2 for ch in m.group(1)).upper()
    m = re.fullmatch(r'#([0-9a-fA-F]{6})', c)
    if m: return '#' + m.group(1).upper()
    raise ValueError('couleur non gérée : ' + c)

def argb(color, alpha=1.0):
    if alpha >= 0.999: return color
    return '#%02X%s' % (round(alpha * 255), color[1:])

def fnum(s):
    s = s.strip()
    return float(s[:-1]) / 100 if s.endswith('%') else float(s)

def fmt(x):
    x = float(x)
    return str(int(x)) if x == int(x) else ('%.4f' % x).rstrip('0').rstrip('.')

INHERITED = ['fill', 'stroke', 'stroke-width', 'stroke-linecap', 'stroke-linejoin',
             'stroke-miterlimit', 'fill-rule', 'fill-opacity', 'stroke-opacity']
SHAPES = ('path', 'circle', 'ellipse', 'rect', 'line', 'polyline', 'polygon')
SKIP = ('defs', 'clipPath', 'mask', 'title', 'desc', 'metadata', 'linearGradient', 'radialGradient', 'style')

def own_props(el):
    props = {}
    for k in INHERITED + ['opacity']:
        if el.get(k) is not None: props[k] = el.get(k).strip()
    st = el.get('style')
    if st:
        for part in st.split(';'):
            if ':' in part:
                k, v = part.split(':', 1)
                k, v = k.strip(), v.strip()
                if k in INHERITED + ['opacity']: props[k] = v
    return props

def parse_transform(t):
    res = []
    if not t: return res
    for name, args in re.findall(r'(\w+)\s*\(([^)]*)\)', t):
        v = [float(a) for a in re.split(r'[\s,]+', args.strip()) if a]
        if name == 'translate': res.append(('translate', v[0], v[1] if len(v) > 1 else 0.0))
        elif name == 'rotate': res.append(('rotate', v[0], v[1] if len(v) > 2 else 0.0, v[2] if len(v) > 2 else 0.0))
        elif name == 'scale': res.append(('scale', v[0], v[1] if len(v) > 1 else v[0]))
        else: raise ValueError('transformation non gérée : ' + name)
    return res

def shape_to_d(el):
    t = local(el.tag); g = lambda k, d=0.0: float(el.get(k, d))
    if t == 'path': return ' '.join(el.get('d').split())
    if t == 'circle':
        cx, cy, r = g('cx'), g('cy'), g('r')
        return f'M{fmt(cx - r)},{fmt(cy)}a{fmt(r)},{fmt(r)} 0 1,0 {fmt(2 * r)},0a{fmt(r)},{fmt(r)} 0 1,0 {fmt(-2 * r)},0z'
    if t == 'ellipse':
        cx, cy, rx, ry = g('cx'), g('cy'), g('rx'), g('ry')
        return f'M{fmt(cx - rx)},{fmt(cy)}a{fmt(rx)},{fmt(ry)} 0 1,0 {fmt(2 * rx)},0a{fmt(rx)},{fmt(ry)} 0 1,0 {fmt(-2 * rx)},0z'
    if t == 'rect':
        x, y, w, h = g('x'), g('y'), g('width'), g('height')
        return f'M{fmt(x)},{fmt(y)}h{fmt(w)}v{fmt(h)}h{fmt(-w)}z'
    if t == 'line':
        return f'M{fmt(g("x1"))},{fmt(g("y1"))}L{fmt(g("x2"))},{fmt(g("y2"))}'
    if t in ('polyline', 'polygon'):
        pts = [float(p) for p in re.split(r'[\s,]+', el.get('points').strip()) if p]
        d = 'M' + ' '.join(f'{fmt(pts[i])},{fmt(pts[i + 1])}' for i in range(0, len(pts), 2))
        return d + ('z' if t == 'polygon' else '')
    raise ValueError(t)

def parse_gradients(root):
    grads = {}
    for el in root.iter():
        t = local(el.tag)
        if t in ('linearGradient', 'radialGradient'):
            if el.get('{http://www.w3.org/1999/xlink}href') or el.get('href'):
                raise ValueError('dégradé avec href non géré')
            if el.get('gradientTransform'):
                raise ValueError('gradientTransform non géré')
            if el.get('gradientUnits', 'objectBoundingBox') != 'userSpaceOnUse':
                raise ValueError('gradientUnits != userSpaceOnUse')
            stops = []
            for s in el:
                if local(s.tag) != 'stop': continue
                sp = {}
                if s.get('style'):
                    for part in s.get('style').split(';'):
                        if ':' in part:
                            k, v = part.split(':', 1); sp[k.strip()] = v.strip()
                col = norm_color(s.get('stop-color', sp.get('stop-color', '#000000'))) or '#000000'
                op = float(s.get('stop-opacity', sp.get('stop-opacity', 1)))
                stops.append((fnum(s.get('offset', '0')), argb(col, op)))
            grads[el.get('id')] = dict(type='linear' if t == 'linearGradient' else 'radial',
                                       a={k: el.get(k) for k in ('x1', 'y1', 'x2', 'y2', 'cx', 'cy', 'r')},
                                       stops=stops)
    return grads

def paint_of(value, default):
    v = (value if value is not None else default)
    if v is None: return None
    v = v.strip()
    if v == 'none': return None
    m = re.fullmatch(r'url\(#([^)]+)\)', v)
    if m: return ('grad', m.group(1))
    return ('color', norm_color(v))

def walk(el, inherited, out):
    tag = local(el.tag)
    if tag in SKIP: return
    props = dict(inherited)
    own = own_props(el)
    for k in INHERITED:
        if k in own: props[k] = own[k]
    trs = parse_transform(el.get('transform'))
    for t in trs: out.append(('open', t))
    if tag in ('svg', 'g'):
        if 'opacity' in own and tag == 'g' and float(own['opacity']) < 0.999:
            print('  ! opacité de groupe ignorée', file=sys.stderr)
        for ch in el: walk(ch, props, out)
    elif tag in SHAPES:
        op = float(own.get('opacity', 1))
        fill = paint_of(props.get('fill'), '#000000')
        stroke = paint_of(props.get('stroke'), 'none')
        out.append(('path', dict(
            d=shape_to_d(el), fill=fill, stroke=stroke,
            fill_alpha=float(props.get('fill-opacity', 1)) * op,
            stroke_alpha=float(props.get('stroke-opacity', 1)) * op,
            stroke_width=float(props.get('stroke-width', 1)),
            cap=props.get('stroke-linecap', 'butt'),
            join=props.get('stroke-linejoin', 'miter'),
            miter=float(props.get('stroke-miterlimit', 4)),
            evenodd=props.get('fill-rule') == 'evenodd')))
    else:
        print(f'  ! élément ignoré : {tag}', file=sys.stderr)
    for t in reversed(trs): out.append(('close', t))

def grad_vd(g, ind):
    a = g['a']; p = ind
    if g['type'] == 'linear':
        head = (f'{p}<gradient android:type="linear" android:startX="{fmt(a["x1"] or 0)}" android:startY="{fmt(a["y1"] or 0)}" '
                f'android:endX="{fmt(a["x2"] or 0)}" android:endY="{fmt(a["y2"] or 0)}">')
    else:
        head = (f'{p}<gradient android:type="radial" android:centerX="{fmt(a["cx"] or 0)}" '
                f'android:centerY="{fmt(a["cy"] or 0)}" android:gradientRadius="{fmt(a["r"] or 0)}">')
    items = ''.join(f'\n{p}  <item android:offset="{fmt(o)}" android:color="{c}"/>' for o, c in g['stops'])
    return head + items + f'\n{p}</gradient>'

def to_vd(nodes, grads, vw, vh, size_dp=48):
    L = ['<vector xmlns:android="http://schemas.android.com/apk/res/android"',
         '    xmlns:aapt="http://schemas.android.com/aapt"',
         f'    android:width="{size_dp}dp"', f'    android:height="{size_dp}dp"',
         f'    android:viewportWidth="{fmt(vw)}"', f'    android:viewportHeight="{fmt(vh)}">']
    depth = 1
    for kind, x in nodes:
        ind = '    ' * depth
        if kind == 'open':
            if x[0] == 'translate': L.append(f'{ind}<group android:translateX="{fmt(x[1])}" android:translateY="{fmt(x[2])}">')
            elif x[0] == 'rotate': L.append(f'{ind}<group android:rotation="{fmt(x[1])}" android:pivotX="{fmt(x[2])}" android:pivotY="{fmt(x[3])}">')
            else: L.append(f'{ind}<group android:scaleX="{fmt(x[1])}" android:scaleY="{fmt(x[2])}">')
            depth += 1
        elif kind == 'close':
            depth -= 1; L.append('    ' * depth + '</group>')
        else:
            at = [f'android:pathData="{x["d"]}"']
            inner = []
            if x['fill']:
                if x['fill'][0] == 'color': at.append(f'android:fillColor="{x["fill"][1]}"')
                else: inner.append(('fillColor', grads[x['fill'][1]]))
                if x['fill_alpha'] < 0.999: at.append(f'android:fillAlpha="{fmt(x["fill_alpha"])}"')
                if x['evenodd']: at.append('android:fillType="evenOdd"')
            if x['stroke']:
                if x['stroke'][0] == 'color': at.append(f'android:strokeColor="{x["stroke"][1]}"')
                else: inner.append(('strokeColor', grads[x['stroke'][1]]))
                at += [f'android:strokeWidth="{fmt(x["stroke_width"])}"']
                if x['cap'] != 'butt': at.append(f'android:strokeLineCap="{x["cap"]}"')
                if x['join'] != 'miter': at.append(f'android:strokeLineJoin="{x["join"]}"')
                if abs(x['miter'] - 4) > 1e-6: at.append(f'android:strokeMiterLimit="{fmt(x["miter"])}"')
                if x['stroke_alpha'] < 0.999: at.append(f'android:strokeAlpha="{fmt(x["stroke_alpha"])}"')
            head = f'{ind}<path\n' + ''.join(f'{ind}    {a}\n' for a in at[:-1]) + f'{ind}    {at[-1]}'
            if not inner:
                L.append(head + '/>')
            else:
                L.append(head + '>')
                for name, g in inner:
                    L.append(f'{ind}  <aapt:attr name="android:{name}">')
                    L.append(grad_vd(g, ind + '    '))
                    L.append(f'{ind}  </aapt:attr>')
                L.append(f'{ind}</path>')
    L.append('</vector>')
    return '\n'.join(L) + '\n'

def to_preview_svg(nodes, grads, vw, vh):
    L = [f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 {fmt(vw)} {fmt(vh)}" width="128" height="128"><defs>']
    for gid, g in grads.items():
        a = g['a']
        if g['type'] == 'linear':
            L.append(f'<linearGradient id="{gid}" gradientUnits="userSpaceOnUse" x1="{a["x1"]}" y1="{a["y1"]}" x2="{a["x2"]}" y2="{a["y2"]}">')
        else:
            L.append(f'<radialGradient id="{gid}" gradientUnits="userSpaceOnUse" cx="{a["cx"]}" cy="{a["cy"]}" r="{a["r"]}">')
        for o, c in g['stops']:
            op = int(c[1:3], 16) / 255 if len(c) == 9 else 1
            L.append(f'<stop offset="{fmt(o)}" stop-color="#{c[-6:]}" stop-opacity="{fmt(op)}"/>')
        L.append('</linearGradient>' if g['type'] == 'linear' else '</radialGradient>')
    L.append('</defs>')
    for kind, x in nodes:
        if kind == 'open':
            if x[0] == 'translate': L.append(f'<g transform="translate({x[1]} {x[2]})">')
            elif x[0] == 'rotate': L.append(f'<g transform="rotate({x[1]} {x[2]} {x[3]})">')
            else: L.append(f'<g transform="scale({x[1]} {x[2]})">')
        elif kind == 'close': L.append('</g>')
        else:
            def paint(p): return 'none' if not p else (f'url(#{p[1]})' if p[0] == 'grad' else p[1])
            s = (f'<path d="{x["d"]}" fill="{paint(x["fill"])}" fill-opacity="{fmt(x["fill_alpha"])}" '
                 f'stroke="{paint(x["stroke"])}" stroke-opacity="{fmt(x["stroke_alpha"])}" stroke-width="{fmt(x["stroke_width"])}" '
                 f'stroke-linecap="{x["cap"]}" stroke-linejoin="{x["join"]}" stroke-miterlimit="{fmt(x["miter"])}"'
                 + (' fill-rule="evenodd"' if x['evenodd'] else '') + '/>')
            L.append(s)
    L.append('</svg>')
    return '\n'.join(L)

def convert(svg_path):
    root = ET.parse(svg_path).getroot()
    vb = [float(v) for v in re.split(r'[\s,]+', root.get('viewBox').strip())]
    grads = parse_gradients(root)
    nodes = []
    walk(root, {}, nodes)
    return nodes, grads, vb[2], vb[3]

if __name__ == '__main__':
    src, dst_vd = sys.argv[1], sys.argv[2]
    nodes, grads, w, h = convert(src)
    open(dst_vd, 'w', encoding='utf-8').write(to_vd(nodes, grads, w, h))
    if len(sys.argv) > 3:
        open(sys.argv[3], 'w', encoding='utf-8').write(to_preview_svg(nodes, grads, w, h))
