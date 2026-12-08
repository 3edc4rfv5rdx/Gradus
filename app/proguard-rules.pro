# The app keeps no reflective code of its own.

# WorkManager's Room database is made by reflection through its no-argument
# constructor, which R8 otherwise strips: the app then dies at start-up with
# NoSuchMethodException: androidx.work.impl.WorkDatabase_Impl.<init>.
-keep class * extends androidx.room.RoomDatabase { <init>(); }
