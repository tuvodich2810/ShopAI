package com.example.shopai.utils

import android.util.Log
import kotlinx.coroutines.CancellationException
import retrofit2.HttpException
import java.io.IOException

suspend fun <T> safeApiCall(call: suspend () -> T): Resource<T> {
    return try {
        Resource.Success(call())
    } catch (e: CancellationException) {
        throw e
    } catch (e: HttpException) {
        Log.d(Constants.LOG_TAG, "HTTP ${e.code()}: ${e.message()}")
        Resource.Error(httpMessage(e.code()), e.code())
    } catch (e: IOException) {
        Log.d(Constants.LOG_TAG, "Network error: ${e.message}")
        Resource.Error("Không có kết nối mạng. Hãy kiểm tra và thử lại.")
    } catch (e: Exception) {
        Log.d(Constants.LOG_TAG, "Unexpected error: ${e.message}")
        Resource.Error("Đã có lỗi xảy ra. Hãy thử lại.")
    }
}

fun httpMessage(code: Int): String = when (code) {
    401, 403 -> "API key không hợp lệ hoặc bị từ chối."
    404 -> "Không tìm thấy dữ liệu."
    429 -> "Hệ thống đang quá tải, hãy thử lại sau ít phút."
    else -> "Lỗi máy chủ ($code)."
}
