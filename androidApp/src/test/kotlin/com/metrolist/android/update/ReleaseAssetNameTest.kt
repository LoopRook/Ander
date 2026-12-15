package com.metrolist.android.update

import com.metrolist.android.BuildConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

// T91: the updater takes the release file named in metroloop.properties and never a Metrolist build.
class ReleaseAssetNameTest {
    private fun asset(name: String) =
        GitHubReleaseAsset(name = name, state = "uploaded", size = 1, downloadUrl = "https://example.invalid/$name")

    private fun release(vararg names: String) =
        GitHubRelease(tagName = "v1.0.0", htmlUrl = "https://github.com/LoopRook/Ander/releases/tag/v1.0.0", assets = names.map(::asset))

    @Test
    fun theReleaseFileNameComesFromMetroLoopProperties() {
        assertEquals("Ander.apk", BuildConfig.RELEASE_APK_NAME)
        assertEquals(BuildConfig.RELEASE_APK_NAME, release(BuildConfig.RELEASE_APK_NAME).apk?.name)
    }

    @Test
    fun aMetrolistBuildIsNeverOffered() {
        for (name in listOf(
            "Metrolist.apk",
            "Metrolist-Android-release.apk",
            "nightly-Metrolist-Android-release.apk",
            "metrolist-android-1.0.0.apk",
        )) {
            assertNull(name, release(name).apk)
        }
    }

    @Test
    fun aMetrolistBuildNextToAnAnderBuildLosesToIt() {
        assertEquals("Ander.apk", release("Metrolist.apk", "Ander.apk", "Ander-debug.apk").apk?.name)
    }
}
