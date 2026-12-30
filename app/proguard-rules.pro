# LiteCloner ProGuard / R8 rules
# Keep Room entities and DAOs safe under minification
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class *
-dontwarn androidx.room.paging.**
