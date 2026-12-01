package app.popcorntime.tv.auth

import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.isActive
import kotlin.coroutines.coroutineContext

sealed interface DeviceLoginState {
    data object Requesting : DeviceLoginState
    data class ShowCode(val code: DeviceCode) : DeviceLoginState
    data class Success(val tokens: Tokens) : DeviceLoginState
    data object Expired : DeviceLoginState
    data object Denied : DeviceLoginState
    data class Failed(val cause: Throwable) : DeviceLoginState
}

/**
 * RFC 8628 device authorization grant: get a code, show it, then poll until the user
 * approves on another device. Polls at the server's interval, adds 5 seconds on
 * `slow_down`, and stops on `expired_token` or `access_denied`.
 */
class DeviceCodeFlow(
    private val api: OAuthApi,
    private val clock: () -> Long = System::currentTimeMillis,
    /** Consecutive network failures tolerated before giving up. */
    private val maxFailures: Int = 3,
) {
    fun run(): Flow<DeviceLoginState> = flow {
        emit(DeviceLoginState.Requesting)
        val code = try {
            api.requestDeviceCode()
        } catch (e: Exception) {
            emit(DeviceLoginState.Failed(e))
            return@flow
        }
        emit(DeviceLoginState.ShowCode(code))

        val deadline = clock() + code.expiresIn * 1000
        var intervalMillis = code.interval.coerceAtLeast(1) * 1000
        var failures = 0
        while (coroutineContext.isActive) {
            delay(intervalMillis)
            if (clock() >= deadline) {
                emit(DeviceLoginState.Expired)
                return@flow
            }
            when (val result = api.pollDeviceToken(code.deviceCode)) {
                is PollResult.Success -> {
                    emit(DeviceLoginState.Success(result.tokens))
                    return@flow
                }
                PollResult.Pending -> failures = 0
                PollResult.SlowDown -> intervalMillis += SLOW_DOWN_STEP_MILLIS
                PollResult.Expired -> {
                    emit(DeviceLoginState.Expired)
                    return@flow
                }
                PollResult.Denied -> {
                    emit(DeviceLoginState.Denied)
                    return@flow
                }
                is PollResult.Failed -> if (++failures >= maxFailures) {
                    emit(DeviceLoginState.Failed(result.cause))
                    return@flow
                }
            }
        }
    }

    companion object {
        const val SLOW_DOWN_STEP_MILLIS = 5_000L
    }
}
