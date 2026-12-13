
package com.example.journeytrack

// RunBabyRun - Milestone 3
// Student Name: Arnold Ruhunda
// Student Number: 3097100

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

// Represents a leaderboard participant.
data class LeaderboardEntry(
    val name: String,
    val steps: Int,
    val isCurrentUser: Boolean = false
)

// Manages local leaderboard records.
class LeaderboardHelper(context: Context) {

    // Stores friend records permanently on the device.
    private val preferences = context.getSharedPreferences(
        "RunBabyRunLeaderboard",
        Context.MODE_PRIVATE
    )

    // Retrieves saved friends from local storage.
    fun getFriends(): List<LeaderboardEntry> {

        val friends = mutableListOf<LeaderboardEntry>()

        val savedData = preferences.getString(
            "friends",
            "[]"
        ) ?: "[]"

        val jsonArray = JSONArray(savedData)

        for (i in 0 until jsonArray.length()) {

            val item = jsonArray.getJSONObject(i)

            friends.add(
                LeaderboardEntry(
                    name = item.getString("name"),
                    steps = item.getInt("steps")
                )
            )
        }

        return friends
    }

    // Converts friend records into JSON and saves them.
    private fun saveFriends(
        friends: List<LeaderboardEntry>
    ) {

        val jsonArray = JSONArray()

        for (friend in friends) {

            val item = JSONObject()

            item.put("name", friend.name)
            item.put("steps", friend.steps)

            jsonArray.put(item)
        }

        preferences.edit()
            .putString("friends", jsonArray.toString())
            .apply()
    }

    // Adds a new friend or updates an existing record.
    fun addFriend(name: String, steps: Int): Boolean {

        val cleanName = name.trim()

        // Validates the entered name and step count.
        if (cleanName.isEmpty() || steps < 0) {
            return false
        }

        val friends = getFriends().toMutableList()

        // Prevents duplicate friend records.
        val existingIndex = friends.indexOfFirst {
            it.name.equals(cleanName, ignoreCase = true)
        }

        val entry = LeaderboardEntry(
            name = cleanName,
            steps = steps
        )

        if (existingIndex >= 0) {
            friends[existingIndex] = entry
        } else {
            friends.add(entry)
        }

        saveFriends(friends)

        return true
    }

    // Removes a friend from the leaderboard.
    fun removeFriend(name: String) {

        val friends = getFriends().filterNot {
            it.name.equals(name, ignoreCase = true)
        }

        saveFriends(friends)
    }

    // Combines the user's steps with friend records.
    fun getLeaderboard(
        userSteps: Int
    ): List<LeaderboardEntry> {

        val entries = getFriends().toMutableList()

        entries.add(
            LeaderboardEntry(
                name = "You",
                steps = userSteps.coerceAtLeast(0),
                isCurrentUser = true
            )
        )

        // Sorts participants by highest step count.
        return entries.sortedByDescending { it.steps }
    }

    // Returns the current user's ranking position.
    fun getUserPosition(userSteps: Int): Int {

        val leaderboard = getLeaderboard(userSteps)

        return leaderboard.indexOfFirst {
            it.isCurrentUser
        } + 1
    }
}
