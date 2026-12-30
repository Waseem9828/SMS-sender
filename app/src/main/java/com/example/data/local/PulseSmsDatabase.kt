package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        MessageTemplateEntity::class,
        CampaignEntity::class,
        SmsLogEntity::class,
    ],
    version = 1,
    exportSchema = false,
)
abstract class PulseSmsDatabase : RoomDatabase() {
    abstract fun templateDao(): TemplateDao
    abstract fun campaignDao(): CampaignDao

    companion object {
        @Volatile
        private var INSTANCE: PulseSmsDatabase? = null

        fun getInstance(context: Context): PulseSmsDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    PulseSmsDatabase::class.java,
                    "pulsesms.db",
                ).fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
