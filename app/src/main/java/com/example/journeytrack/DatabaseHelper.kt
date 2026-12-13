
package com.example.journeytrack

// RunBabyRun - Milestone 3
// Student Name: Arnold Ruhunda
// Student Number: 3097100

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

// Represents a completed running session.
data class RunSession(
    val id: Int,
    val date: String,
    val steps: Int,
    val distance: Double,
    val calories: Int,
    val duration: Int
)

// Manages permanent storage of running sessions.
class DatabaseHelper(context: Context) :
    SQLiteOpenHelper(context, DATABASE_NAME, null, DATABASE_VERSION) {

    companion object {
        private const val DATABASE_NAME = "RunBabyRun.db"
        private const val DATABASE_VERSION = 1

        private const val TABLE_RUNS = "run_sessions"

        private const val COLUMN_ID = "id"
        private const val COLUMN_DATE = "date"
        private const val COLUMN_STEPS = "steps"
        private const val COLUMN_DISTANCE = "distance"
        private const val COLUMN_CALORIES = "calories"
        private const val COLUMN_DURATION = "duration"
    }

    // Creates the database table on first use.
    override fun onCreate(db: SQLiteDatabase) {

        val createTable = """
            CREATE TABLE $TABLE_RUNS (
                $COLUMN_ID INTEGER PRIMARY KEY AUTOINCREMENT,
                $COLUMN_DATE TEXT NOT NULL,
                $COLUMN_STEPS INTEGER NOT NULL,
                $COLUMN_DISTANCE REAL NOT NULL,
                $COLUMN_CALORIES INTEGER NOT NULL,
                $COLUMN_DURATION INTEGER NOT NULL
            )
        """.trimIndent()

        db.execSQL(createTable)
    }

    // Handles future database version changes.
    override fun onUpgrade(
        db: SQLiteDatabase,
        oldVersion: Int,
        newVersion: Int
    ) {
        // Version 1 has no migrations yet.
        // Add migrations here for future versions.
    }

    // Saves a completed running session.
    fun insertRun(
        date: String,
        steps: Int,
        distance: Double,
        calories: Int,
        duration: Int
    ): Long {

        val values = ContentValues().apply {
            put(COLUMN_DATE, date)
            put(COLUMN_STEPS, steps)
            put(COLUMN_DISTANCE, distance)
            put(COLUMN_CALORIES, calories)
            put(COLUMN_DURATION, duration)
        }

        return writableDatabase.insert(
            TABLE_RUNS,
            null,
            values
        )
    }

    // Retrieves saved sessions, newest first.
    fun getAllRuns(): List<RunSession> {

        val runs = mutableListOf<RunSession>()

        readableDatabase.query(
            TABLE_RUNS,
            null,
            null,
            null,
            null,
            null,
            "$COLUMN_ID DESC"
        ).use { cursor ->

            while (cursor.moveToNext()) {

                val run = RunSession(
                    id = cursor.getInt(
                        cursor.getColumnIndexOrThrow(COLUMN_ID)
                    ),
                    date = cursor.getString(
                        cursor.getColumnIndexOrThrow(COLUMN_DATE)
                    ),
                    steps = cursor.getInt(
                        cursor.getColumnIndexOrThrow(COLUMN_STEPS)
                    ),
                    distance = cursor.getDouble(
                        cursor.getColumnIndexOrThrow(COLUMN_DISTANCE)
                    ),
                    calories = cursor.getInt(
                        cursor.getColumnIndexOrThrow(COLUMN_CALORIES)
                    ),
                    duration = cursor.getInt(
                        cursor.getColumnIndexOrThrow(COLUMN_DURATION)
                    )
                )

                runs.add(run)
            }
        }

        return runs
    }

    // Calculates total steps from saved runs.
    fun getTotalSteps(): Int {
        return getAllRuns().sumOf { it.steps }
    }

    // Calculates total distance in kilometres.
    fun getTotalDistance(): Double {
        return getAllRuns().sumOf { it.distance }
    }

    // Calculates total estimated calories.
    fun getTotalCalories(): Int {
        return getAllRuns().sumOf { it.calories }
    }

    // Calculates total running duration in seconds.
    fun getTotalDuration(): Int {
        return getAllRuns().sumOf { it.duration }
    }

    // Returns the number of completed sessions.
    fun getTotalRuns(): Int {
        return getAllRuns().size
    }
}
