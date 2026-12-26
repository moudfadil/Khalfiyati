# Keep Room database entities & generated implementations
-keep class com.khalfiyati.app.data.local.** { *; }
-keep class * extends androidx.room.RoomDatabase { *; }

# Keep WorkManager workers and BroadcastReceivers instantiated reflectively
-keep class com.khalfiyati.app.scheduler.ApplyWallpaperWorker { *; }
-keep class com.khalfiyati.app.scheduler.ScheduleAlarmReceiver { *; }
-keep class com.khalfiyati.app.scheduler.BootReceiver { *; }
-keep class com.khalfiyati.app.update.** { *; }
-keep class com.khalfiyati.app.KhalfiyatiApp { *; }

# Keep enums serialized by name in Room/DataStore
-keepclassmembers enum com.khalfiyati.app.domain.model.** { *; }
