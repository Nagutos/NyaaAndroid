package com.nagutos.nyaaandroid.utils

import androidx.annotation.StringRes
import com.nagutos.nyaaandroid.R
import com.nagutos.nyaaandroid.network.UnreadablePageException
import retrofit2.HttpException
import java.io.IOException

/** Nyaa answers 404 for a deleted torrent and for an unknown uploader. */
fun Throwable.isNotFound(): Boolean = this is HttpException && code() == 404

/** A message the user can understand for a failed request, instead of the exception's text. */
@StringRes
fun Throwable.errorMessageRes(): Int = when {
    isNotFound() -> R.string.error_not_found
    this is HttpException -> R.string.error_server
    this is UnreadablePageException -> R.string.error_unreadable
    this is IOException -> R.string.error_network
    else -> R.string.error_unknown
}
