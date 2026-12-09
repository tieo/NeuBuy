import java.io.File
import java.util.Properties

plugins {
    id("com.android.application")
}

// The release key lives outside the repository. Its folder holds the PKCS12 keystore and a file
// with its password; NEUBUY_ANDROID_KEY_DIR points elsewhere when the default does not apply.
val keyDir = File(
    System.getenv("NEUBUY_ANDROID_KEY_DIR")
        ?: "${System.getProperty("user.home")}/.local/share/neubuy-android",
)
val keystoreFile = File(keyDir, "keystore")
val releasePassword = File(keyDir, "password").takeIf { it.exists() }?.readText()?.trim()

// The app's id and the site it opens are the owner's own and stay out of the repository: they come
// from local.properties (neubuy.applicationId, neubuy.host), which git ignores, and a build without
// them makes an app for the placeholder site. Changing the id makes another app to the phone, and
// the site's assetlinks.json names the id it trusts.
val local = Properties().apply {
    rootProject.file("local.properties").takeIf { it.exists() }?.inputStream()?.use { load(it) }
}
val appId: String = local.getProperty("neubuy.applicationId") ?: "app.neubuy"
val host: String = local.getProperty("neubuy.host") ?: "neubuy.example.org"

android {
    namespace = "app.neubuy"
    compileSdk = 36

    buildFeatures {
        resValues = true
    }

    defaultConfig {
        applicationId = appId
        minSdk = 26
        targetSdk = 36
        versionCode = 3
        versionName = "1.2"
        resValue("string", "host", host)
        resValue("string", "launch_url", "https://$host/")
        // Quotes escaped for the string resource it becomes, as strings.xml wrote them.
        resValue(
            "string",
            "asset_statements",
            "[{\\\"relation\\\": [\\\"delegate_permission/common.handle_all_urls\\\"], \\\"target\\\": {\\\"namespace\\\": \\\"web\\\", \\\"site\\\": \\\"https://$host\\\"}}]",
        )
    }

    signingConfigs {
        if (keystoreFile.exists() && releasePassword != null) {
            create("release") {
                storeFile = keystoreFile
                storePassword = releasePassword
                keyAlias = "neubuy"
                keyPassword = releasePassword
                storeType = "PKCS12"
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.findByName("release")
        }
    }
}

dependencies {
    implementation("com.google.androidbrowserhelper:androidbrowserhelper:2.7.4")
}
