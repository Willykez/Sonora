# SONORA R8 rules. Libraries (Media3, Room, Coil, DataStore, WorkManager, coroutines)
# ship their own consumer rules, so broad -keep rules here would only block shrinking.

# Readable crash stack traces (use with mapping.txt from the CI artifacts)
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Enum names are stored in preferences and the database
-keepclassmembers enum com.example.** {
    <fields>;
    public static **[] values();
    public static ** valueOf(java.lang.String);
}
