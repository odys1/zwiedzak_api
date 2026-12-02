package com.zwiedzak.data.network

import com.zwiedzak.data.model.AuthResponse
import com.zwiedzak.data.model.LoginRequest
import com.zwiedzak.data.model.NearbyPlacesResponse
import com.zwiedzak.data.model.Place
import com.zwiedzak.data.model.PlaceVisitsResponse
import com.zwiedzak.data.model.RegisterRequest
import com.zwiedzak.data.model.RegistrationResponse
import com.zwiedzak.data.model.ResendRegistrationRequest
import com.zwiedzak.data.model.VerifyRegistrationRequest
import com.zwiedzak.data.model.CategoriesResponse
import com.zwiedzak.data.model.CategoryNameRequest
import com.zwiedzak.data.model.CurrentUserResponse
import com.zwiedzak.data.model.PlaceCategory
import com.zwiedzak.data.model.CreatePlaceRequest
import com.zwiedzak.data.model.SubmitRatingRequest
import com.zwiedzak.data.model.UpdateVisitStatusRequest
import com.zwiedzak.data.model.TravelGroup
import com.zwiedzak.data.model.GroupsResponse
import com.zwiedzak.data.model.CreateGroupRequest
import com.zwiedzak.data.model.GroupMembersResponse
import com.zwiedzak.data.model.GroupInvitation
import com.zwiedzak.data.model.InvitationRequest
import com.zwiedzak.data.model.InvitationPreview
import com.zwiedzak.data.model.AcceptedInvitation
import com.zwiedzak.data.model.GroupMessageRequest
import com.zwiedzak.data.model.GroupActionResponse
import com.zwiedzak.data.model.GroupContents
import okhttp3.MultipartBody
import okhttp3.RequestBody
import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.DELETE
import retrofit2.http.Multipart
import retrofit2.http.POST
import retrofit2.http.Part
import retrofit2.http.Path
import retrofit2.http.PUT
import retrofit2.http.PATCH
import retrofit2.http.Query

interface ApiService {
    @GET("api/v1/groups")
    suspend fun getGroups(): GroupsResponse

    @POST("api/v1/groups")
    suspend fun createGroup(@Body request: CreateGroupRequest): TravelGroup

    @DELETE("api/v1/groups/{id}")
    suspend fun deleteGroup(
        @Path("id") id: String, @Query("confirmNonEmpty") confirmNonEmpty: Boolean = false
    ): Response<Unit>

    @GET("api/v1/groups/{id}/contents")
    suspend fun getGroupContents(@Path("id") id: String): GroupContents

    @POST("api/v1/groups/{id}/clear")
    suspend fun clearGroup(@Path("id") id: String): GroupActionResponse

    @GET("api/v1/groups/{id}/members")
    suspend fun getGroupMembers(@Path("id") id: String): GroupMembersResponse

    @DELETE("api/v1/groups/{id}/members/{memberId}")
    suspend fun removeGroupMember(@Path("id") id: String, @Path("memberId") memberId: String): GroupActionResponse

    @POST("api/v1/groups/{id}/invitations")
    suspend fun createGroupInvitation(@Path("id") id: String): GroupInvitation

    @POST("api/v1/group-invitations/preview")
    suspend fun previewGroupInvitation(@Body request: InvitationRequest): InvitationPreview

    @POST("api/v1/group-invitations/accept")
    suspend fun acceptGroupInvitation(@Body request: InvitationRequest): AcceptedInvitation

    @POST("api/v1/groups/{id}/members/{memberId}/message")
    suspend fun sendGroupMessage(
        @Path("id") id: String, @Path("memberId") memberId: String, @Body request: GroupMessageRequest
    ): GroupActionResponse

    @GET("api/v1/categories")
    suspend fun getCategories(): CategoriesResponse

    @GET("api/v1/me")
    suspend fun getCurrentUser(): CurrentUserResponse

    @POST("api/v1/admin/categories")
    suspend fun createCategory(@Body request: CategoryNameRequest): PlaceCategory

    @PATCH("api/v1/admin/categories/{code}")
    suspend fun renameCategory(@Path("code") code: String, @Body request: CategoryNameRequest): PlaceCategory

    @DELETE("api/v1/admin/categories/{code}")
    suspend fun deleteCategory(@Path("code") code: String): Response<Unit>

    @POST("api/v1/auth/register")
    suspend fun register(
        @Body request: RegisterRequest
    ): RegistrationResponse

    @POST("api/v1/auth/register/verify")
    suspend fun verifyRegistration(
        @Body request: VerifyRegistrationRequest
    ): AuthResponse

    @POST("api/v1/auth/register/resend")
    suspend fun resendRegistration(
        @Body request: ResendRegistrationRequest
    )

    @POST("api/v1/auth/login")
    suspend fun login(
        @Body request: LoginRequest
    ): AuthResponse

    @GET("api/v1/places/nearby")
    suspend fun getNearbyPlaces(
        @Query("lat") latitude: Double,
        @Query("lng") longitude: Double,
        @Query("radiusMeters") radiusMeters: Int = 10000,
        @Query("limit") limit: Int = 50,
        @Query("food") food: Boolean? = null,
        @Query("mine") mine: Boolean? = null
    ): NearbyPlacesResponse

    @GET("api/v1/places/search")
    suspend fun searchPlaces(
        @Query("name") name: String? = null,
        @Query("address") address: String? = null,
        @Query("visited") visited: Boolean? = null,
        @Query("limit") limit: Int? = null,
        @Query("mine") mine: Boolean? = null
    ): NearbyPlacesResponse

    @GET("api/v1/places/{id}")
    suspend fun getPlaceDetails(
        @Path("id") id: String
    ): Place

    @POST("api/v1/places")
    suspend fun createPlace(
        @Body request: CreatePlaceRequest
    ): Response<ResponseBody>

    @PATCH("api/v1/places/{id}")
    suspend fun editPlace(
        @Path("id") id: String,
        @Body body: RequestBody
    ): Response<ResponseBody>

    @PUT("api/v1/places/{id}/me")
    suspend fun updateVisitStatus(
        @Path("id") id: String,
        @Body request: UpdateVisitStatusRequest
    ): Response<Unit>

    @GET("api/v1/places/{id}/visits")
    suspend fun getPlaceVisits(
        @Path("id") id: String,
        @Query("limit") limit: Int = 5,
        @Query("offset") offset: Int = 0
    ): PlaceVisitsResponse

    @Multipart
    @POST("api/v1/places/{id}/images")
    suspend fun uploadPlaceImage(
        @Path("id") id: String,
        @Part image: MultipartBody.Part,
        @Part("caption") caption: RequestBody?
    ): Response<Unit>

    @POST("api/v1/places/{id}/ratings")
    suspend fun submitRating(
        @Path("id") id: String,
        @Body request: SubmitRatingRequest
    ): Response<Unit>

    @GET("health")
    suspend fun checkHealth(): Map<String, Any>
}
