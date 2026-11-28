
package com.kotlin.wandr.data.remote.datasource

import com.kotlin.wandr.data.remote.dto.NotificationDto
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.query.Columns
import io.github.jan.supabase.postgrest.query.Order
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class NotificationRemoteDataSource @Inject constructor(
    private val supabase: SupabaseClient,
) {

    fun currentUserId(): String =
        supabase.requireUserId()

    suspend fun fetchNotifications(
        userId: String,
    ): List<NotificationDto> {

        check(currentUserId() == userId) {
            "User session changed."
        }

        return supabase.from("notifications")
            .select(
                Columns.raw(
                    """
                    id,
                    user_id,
                    type,
                    content,
                    read_status,
                    created_at
                    """.trimIndent()
                )
            ) {
                filter {
                    eq("user_id", userId)
                }

                order(
                    column = "created_at",
                    order = Order.DESCENDING,
                )
            }
            .decodeList()
    }

    suspend fun markAsRead(
        userId: String,
        notificationId: String,
    ) {

        check(currentUserId() == userId) {
            "User session changed."
        }

        supabase.from("notifications")
            .update({
                set("read_status", true)
            }) {
                filter {
                    eq("id", notificationId)
                    eq("user_id", userId)
                    eq("read_status", false)
                }
            }
    }

    suspend fun markAllAsRead(
        userId: String,
    ) {

        check(currentUserId() == userId) {
            "User session changed."
        }

        supabase.from("notifications")
            .update({
                set("read_status", true)
            }) {
                filter {
                    eq("user_id", userId)
                    eq("read_status", false)
                }
            }
    }
}

