# WeekWise ProGuard / R8 Rules

# Keep Room database, DAOs, and entities
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class *
-dontwarn androidx.room.paging.**

# Keep Enum values() / valueOf() used by Room TypeConverters and BackupRepository
-keepclassmembers enum * {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

# Keep Hilt / WorkManager assisted workers
-keepclassmembers class * extends androidx.work.CoroutineWorker {
    public <init>(android.content.Context, androidx.work.WorkerParameters, ...);
}

# Coroutines
-dontwarn kotlinx.coroutines.**
