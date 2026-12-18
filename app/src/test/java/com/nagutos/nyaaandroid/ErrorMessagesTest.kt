package com.nagutos.nyaaandroid

import com.nagutos.nyaaandroid.network.UnreadablePageException
import com.nagutos.nyaaandroid.utils.errorMessageRes
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response
import java.net.UnknownHostException

class ErrorMessagesTest {
    private fun http(code: Int) = HttpException(Response.error<Any>(code, "".toResponseBody()))

    @Test
    fun eachFailureGetsItsOwnMessage() {
        assertEquals(R.string.error_not_found, http(404).errorMessageRes())
        assertEquals(R.string.error_server, http(503).errorMessageRes())
        assertEquals(R.string.error_network, UnknownHostException("nyaa.si").errorMessageRes())
        assertEquals(R.string.error_unreadable, UnreadablePageException().errorMessageRes())
        assertEquals(R.string.error_unknown, IllegalStateException().errorMessageRes())
    }
}
