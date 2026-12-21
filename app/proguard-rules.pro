# Les réglages sont enregistrés par le nom des énumérations : on les garde intactes.
-keep enum com.example.meteo.data.** { *; }
-keepclassmembers enum * {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}
