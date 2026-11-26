package me.travel.journal.application

import me.travel.journal.data.MutationResult
import me.travel.journal.data.ProfileRole
import me.travel.journal.data.ProfileStore
import me.travel.journal.data.profileAvatarAssetId

/** Names and media share the same profile lock, so a rename preserves the latest applied avatar. */
class ProfileActions(val store: ProfileStore) {
    fun updateAgentProfile(name: String): MutationResult = rename(ProfileRole.assistant, name)
    fun updateUserProfile(name: String): MutationResult = rename(ProfileRole.user, name)

    private fun rename(role: ProfileRole, name: String): MutationResult = synchronized(store) {
        val avatar = store.profile(role).profileAvatarAssetId()
        store.update(role, name, avatar)
    }
}
