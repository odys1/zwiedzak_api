package com.zwiedzak.data.model

data class TravelGroup(val id: String, val name: String, val isOwner: Boolean)
data class GroupsResponse(val items: List<TravelGroup>)
data class GroupContents(
    val members: Int, val places: Int, val images: Int, val invitations: Int, val hasData: Boolean
)
data class CreateGroupRequest(val name: String)
data class GroupMember(val id: String, val email: String, val isOwner: Boolean)
data class GroupMembersResponse(val items: List<GroupMember>)
data class GroupInvitation(val link: String, val expiresInSeconds: Long)
data class InvitationRequest(val token: String)
data class InvitationPreview(val id: String, val name: String)
data class AcceptedInvitation(val groupId: String)
data class GroupMessageRequest(val message: String)
data class GroupActionResponse(val removed: Boolean? = null, val sent: Boolean? = null)
