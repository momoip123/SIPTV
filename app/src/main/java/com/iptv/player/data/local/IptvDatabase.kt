package com.iptv.player.data.local

import android.content.Context
import android.util.Log
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.iptv.player.data.local.dao.AppSettingsDao
import com.iptv.player.data.local.dao.ChannelDao
import com.iptv.player.data.local.dao.ChannelGroupDao
import com.iptv.player.data.local.dao.EpgChannelDao
import com.iptv.player.data.local.dao.EpgProgramDao
import com.iptv.player.data.local.dao.EpgSourceDao
import com.iptv.player.data.local.dao.FavoriteDao
import com.iptv.player.data.local.dao.LiveSourceDao
import com.iptv.player.data.local.dao.PlaybackHistoryDao
import com.iptv.player.data.local.entity.AppSettingsEntity
import com.iptv.player.data.local.entity.ChannelEntity
import com.iptv.player.data.local.entity.ChannelGroupEntity
import com.iptv.player.data.local.entity.EpgChannelEntity
import com.iptv.player.data.local.entity.EpgProgramEntity
import com.iptv.player.data.local.entity.EpgSourceEntity
import com.iptv.player.data.local.entity.FavoriteEntity
import com.iptv.player.data.local.entity.LiveSourceEntity
import com.iptv.player.data.local.entity.PlaybackHistoryEntity
import com.iptv.player.core.util.CrashLogger
import java.io.File

@Database(
    entities = [
        LiveSourceEntity::class,
        ChannelEntity::class,
        ChannelGroupEntity::class,
        EpgSourceEntity::class,
        EpgChannelEntity::class,
        EpgProgramEntity::class,
        FavoriteEntity::class,
        PlaybackHistoryEntity::class,
        AppSettingsEntity::class
    ],
    version = 3,
    exportSchema = true
)
abstract class IptvDatabase : RoomDatabase() {

    abstract fun liveSourceDao(): LiveSourceDao
    abstract fun channelDao(): ChannelDao
    abstract fun channelGroupDao(): ChannelGroupDao
    abstract fun epgSourceDao(): EpgSourceDao
    abstract fun epgChannelDao(): EpgChannelDao
    abstract fun epgProgramDao(): EpgProgramDao
    abstract fun favoriteDao(): FavoriteDao
    abstract fun playbackHistoryDao(): PlaybackHistoryDao
    abstract fun appSettingsDao(): AppSettingsDao

    companion object {
        private const val DB_NAME = "iptv_player.db"

        @Volatile
        private var instance: IptvDatabase? = null

        fun get(context: Context): IptvDatabase =
            instance ?: synchronized(this) {
                instance ?: openOrRecover(context.applicationContext).also { instance = it }
            }

        /**
         * 先在构建阶段把库真正打开一次：数据库文件损坏（写盘时被杀进程、闪存坏块）
         * 的时候 Room 会在第一次查询抛 SQLiteException，那一刻通常发生在首页加载频道，
         * 用户看到的就是「一打开就闪退」。这里提前发现，把坏库挪走重建，功能照常可用。
         */
        private fun openOrRecover(context: Context): IptvDatabase {
            val first = build(context)
            val failure = runCatching { first.openHelper.writableDatabase }.exceptionOrNull()
            if (failure == null) return first
            Log.e("IptvDatabase", "open failed, rebuilding database", failure)
            CrashLogger.record(context, "db-recovered", failure)
            runCatching { first.close() }
            quarantine(context)
            return build(context)
        }

        /** 把损坏的库连同 -wal/-shm/-journal 一起改名留档，方便回传排查 */
        private fun quarantine(context: Context) {
            val path = context.getDatabasePath(DB_NAME).absolutePath
            val stamp = System.currentTimeMillis()
            for (suffix in listOf("", "-wal", "-shm", "-journal")) {
                val file = File(path + suffix)
                if (!file.exists()) continue
                runCatching { file.renameTo(File("$path.corrupt-$stamp$suffix")) }
            }
        }

        /** 1 → 2：节目源新增自定义 User-Agent 列 */
        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE live_source ADD COLUMN user_agent TEXT")
            }
        }

        /** 2 → 3：频道新增回看参数列 */
        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                addColumnIfMissing(db, "channel", "catchup", "TEXT")
                addColumnIfMissing(db, "channel", "catchup_source", "TEXT")
                addColumnIfMissing(db, "channel", "catchup_days", "INTEGER")
            }
        }

        /** 幂等加列：升级中断或用户装过带该列的构建时不会因重复列导致迁移失败 */
        private fun addColumnIfMissing(
            db: SupportSQLiteDatabase,
            table: String,
            column: String,
            type: String
        ) {
            val exists = runCatching {
                db.query("PRAGMA table_info($table)").use { cursor ->
                    val nameIndex = cursor.getColumnIndex("name")
                    var found = false
                    while (cursor.moveToNext()) {
                        if (nameIndex >= 0 && cursor.getString(nameIndex) == column) {
                            found = true
                            break
                        }
                    }
                    found
                }
            }.getOrDefault(false)
            if (!exists) db.execSQL("ALTER TABLE $table ADD COLUMN $column $type")
        }

        private fun build(context: Context): IptvDatabase =
            Room.databaseBuilder(context, IptvDatabase::class.java, DB_NAME)
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                // 版本升级时禁止破坏性迁移，必须补充 Migration，保证用户数据不丢失；
                // 但用户装回旧版本（库版本高于代码）时 Room 会直接抛异常闪退，这种情况允许重建
                .fallbackToDestructiveMigrationOnDowngrade()
                .build()
    }
}
