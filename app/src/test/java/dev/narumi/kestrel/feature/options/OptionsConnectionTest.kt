package dev.narumi.kestrel.feature.options

import dev.narumi.kestrel.R
import dev.narumi.kestrel.core.cloud.CloudErrorContext
import dev.narumi.kestrel.core.cloud.CloudMessage
import dev.narumi.kestrel.core.cloud.CloudMessageId
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.IOException

class OptionsConnectionTest {
    @Test
    fun failedDisableBlocksLogoutAndRetryDisablesBeforeRemovingTheSession() =
        runBlocking {
            val events = mutableListOf<String>()
            var error: OptionsMessage? = null

            suspend fun signOut(disableSucceeds: Boolean) {
                runCloudAction(setLoading = {}, setError = { error = it }, setMessage = {}) {
                    signOutAfterRemoteDisabled(
                        remoteEnabled = true,
                        disable = {
                            events += "disable"
                            disableSucceeds
                        },
                        failure = { null },
                        logout = { events += "logout" },
                    )
                }
            }

            signOut(false)
            assertEquals(listOf("disable"), events)
            assertEquals(OptionsMessage.Cloud(CloudMessage(CloudMessageId.RemoteStillEnabled)), error)
            signOut(true)
            assertNull(error)
            assertEquals(listOf("disable", "disable", "logout"), events)
        }

    @Test
    fun ordinarySignOutDoesNotRegisterOrDisableADevice() =
        runBlocking {
            var logouts = 0
            signOutAfterRemoteDisabled(
                remoteEnabled = false,
                disable = { error("Unexpected remote change") },
                failure = { error("Unexpected remote error") },
                logout = { logouts++ },
            )
            assertEquals(1, logouts)
        }

    @Test
    fun failedSyncClearsOldSuccessAndRetryClearsTheFailure() =
        runBlocking {
            val loading = mutableListOf<Boolean>()
            val success = optionsMessage(R.string.options_sync_complete)
            var message: OptionsMessage? = success
            var failure: OptionsMessage? = null
            var attempts = 0

            suspend fun sync() {
                runCloudAction(
                    setLoading = { loading += it },
                    setError = { failure = it },
                    setMessage = { message = it },
                    errorContext = CloudErrorContext.Sync,
                ) {
                    attempts++
                    if (attempts == 1) throw IOException()
                    message = success
                }
            }

            sync()
            assertEquals(IOException().toOptionsError(CloudErrorContext.Sync), failure)
            assertNull(message)
            sync()
            assertEquals(2, attempts)
            assertEquals(listOf(true, false, true, false), loading)
            assertNull(failure)
            assertEquals(success, message)
        }
}
