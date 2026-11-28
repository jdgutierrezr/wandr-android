package com.kotlin.wandr.core.error

import android.util.Log
import io.github.jan.supabase.exceptions.HttpRequestException
import io.github.jan.supabase.exceptions.RestException
import io.github.jan.supabase.exceptions.UnauthorizedRestException
import io.ktor.client.plugins.HttpRequestTimeoutException
import java.io.IOException
import kotlin.coroutines.cancellation.CancellationException

object ErrorMapper {

    fun map(throwable: Throwable): AppError = when (throwable) {
        is AppException -> throwable.error
        is HttpRequestException, is HttpRequestTimeoutException, is IOException -> AppError.Network
        is UnauthorizedRestException -> AppError.Unauthorized
        is RestException -> AppError.Server(friendly(throwable.error))
        is NotAuthenticatedException -> AppError.Unauthorized
        else -> AppError.Unknown(throwable.message ?: "Something went wrong")
    }
}

// Supabase answers with codes like "invalid_credentials"
internal fun friendly(code: String): String = when (code) {
    "invalid_credentials" -> "Wrong email or password"
    "email_not_confirmed" -> "Confirm your email first. Open the link we sent you and try again"
    "over_email_send_rate_limit" -> "We already sent you an email. Wait a minute before asking for another one"
    "over_request_rate_limit" -> "Too many attempts. Wait a minute and try again"
    "weak_password" -> "Choose a stronger password, at least 6 characters"
    "email_address_invalid", "validation_failed" -> "Check that the email is written correctly"
    "user_already_exists", "email_exists" -> AppError.EmailTaken.message
    else -> if (code.matches(Regex("[a-z0-9_]+"))) "Something went wrong. Please try again" else code
}

class NotAuthenticatedException : IllegalStateException("Not authenticated")

suspend fun <T> safeCall(block: suspend () -> T): Result<T> = try {
    Result.success(block())
} catch (e: CancellationException) {
    throw e
} catch (e: Throwable) {
    val error = ErrorMapper.map(e)
    // The UI only shows a friendly message; Logcat keeps the real cause (filter by "WandrError")
    Log.w(LOG_TAG, "${error::class.simpleName}: ${error.message}", e)
    Result.failure(AppException(error))
}

private const val LOG_TAG = "WandrError"
