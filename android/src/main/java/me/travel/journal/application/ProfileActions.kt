package me.travel.journal.application

import me.travel.journal.data.MutationResult
import me.travel.journal.data.ProfileRole
import me.travel.journal.data.ProfileStore

/** Names and media share the same profile lock, so a rename preserves the latest applied avatar. */
class ProfileActions(val store: ProfileStore) {
    fun updateAgentProfile(name: String): MutationResult = updateNames(mapOf(ProfileRole.assistant to name))
    fun updateUserProfile(name: String): MutationResult = updateNames(mapOf(ProfileRole.user to name))
    fun updateNames(names: Map<ProfileRole, String>): MutationResult = store.rename(names)
}
