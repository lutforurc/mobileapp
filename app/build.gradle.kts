import java.net.URI
import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

// Dev-only login prefill, sourced from local.properties (which is untracked) so
// real credentials never live in source control or ship inside a release binary.
// To enable prefill in your local debug builds, add to local.properties:
//   dev.login.identifier=you@example.com
//   dev.login.password=your-password
val devLoginProps = Properties().apply {
    val f = rootProject.file("local.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}

// Release signing, sourced from keystore.properties (untracked, alongside the
// keystore itself) so the credentials never enter source control. Absent on a
// fresh clone: configuration still succeeds and debug builds are unaffected,
// but packaging a release stops with an error (see the end of this file) rather
// than quietly producing an unsigned APK/AAB that Play would reject.
//
// Losing the keystore or its password means the published app can never be
// updated again: Android rejects an update signed by a different key. Back both
// up somewhere durable.
val keystoreProps = Properties().apply {
    val f = rootProject.file("keystore.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}
val hasReleaseSigning = keystoreProps.getProperty("storeFile")
    ?.let { rootProject.file(it).exists() } == true

// Single source of truth for the backend API base URL. Change it here to
// repoint every build type (must end with a trailing slash for Retrofit).
// val baseUrl = "https://aft.cashbookbd.com/api/"

// val baseUrl = "https://eworld.cashbookbd.com/api/"
// val baseUrl = "https://sinthia.cashbookbd.com/api/" 
// val baseUrl = "https://nibirnirman.cashbookbd.com/api/"
// val baseUrl = "https://gme.cashbookbd.com/api/" 
// val baseUrl = "https://krf.cashbookbd.com/api/" 
// val baseUrl = "https://scn.cashbookbd.com/api/" 
// val baseUrl = "https://mbdpp.cashbookbd.com/api/" 
//val baseUrl = "https://kps.cashbookbd.com/api/"
// val baseUrl = "https://kbr.cashbookbd.com/api/"
val baseUrl = "https://my.cashbookbd.com/api/"
// val baseUrl = "https://ppd.cashbookbd.com/api/"
 // val baseUrl = "http://cashbook_api.test/api/"

/**
 * Per-tenant branding. The tenant key is the base URL's subdomain, so switching
 * `baseUrl` above also switches the branding — no second place to keep in step.
 *
 * Assets live in `src/tenants/<key>/res` and are named identically for every
 * tenant (drawable/logo.png, and ic_launcher in the mipmap density folders), so
 * the app just references `R.drawable.logo` / `@mipmap/ic_launcher` with no
 * per-tenant branching.
 *
 * `src/tenants/default/res` is laid down first and the tenant's files are copied
 * over it, so a tenant overrides only what it actually ships and inherits the
 * rest — a tenant with just a logo keeps the stock launcher icon rather than
 * losing it, or worse, inheriting another tenant's. These must NOT live in
 * `src/main/res`: a resource declared there as well would collide, and anything
 * tenant-specific left there would ship to every tenant.
 */
val tenantKey: String = Regex("""^https?://([^./:]+)""")
    .find(baseUrl)?.groupValues?.get(1).orEmpty()

// Keyed by tenant so switching tenants can't leave the previous one's artwork
// behind in the output directory. Resolved to a plain File because the Android
// source-set API rejects a Provider; prepareTenantRes is wired to preBuild below
// so the directory still exists before anything reads it.
val tenantResDir: File = layout.buildDirectory.dir("tenantRes/$tenantKey").get().asFile

// Whether the merged `logo_dark` (the mark in white ink, drawn bare on the blue
// zone of the sign-in screen) really is this tenant's mark. The default set's
// logo_dark is inherited by everyone, so it only counts when the tenant ships
// its own, or ships no logo at all and so wears the default mark throughout.
// False -> the screen keeps the tenant's logo.png on a white plate.
val tenantDrawables: File = file("src/tenants/$tenantKey/res/drawable")
val logoHasWhiteInk: Boolean =
    tenantDrawables.resolve("logo_dark.png").exists() || !tenantDrawables.resolve("logo.png").exists()

// Sync, not Copy: the output must mirror the sources exactly. A Copy leaves
// behind files that were since deleted from the source, which would keep
// shipping resources long after they were removed.
val prepareTenantRes = tasks.register<Sync>("prepareTenantRes") {
    description = "Overlays the active tenant's resources onto the default set."
    from("src/tenants/default/res")
    // CashBookBD's own artwork (navy launcher icon, the moving splash): only for a
    // tenant that wears that mark, laid over the default set and under the tenant's.
    if (logoHasWhiteInk) from("src/brandmark/res")
    file("src/tenants/$tenantKey/res").takeIf { it.isDirectory }?.let { from(it) }
    into(tenantResDir)
    // Later sources win, which is what makes the tenant override the default.
    duplicatesStrategy = DuplicatesStrategy.INCLUDE
}

/** Wraps a value as a valid Java string literal for buildConfigField. */
fun javaStringLiteral(value: String): String {
    val escaped = value
        .replace("\\", "\\\\")
        .replace("\"", "\\\"")
        .replace("\n", "\\n")
        .replace("\r", "\\r")
    return "\"$escaped\""
}

android {
    namespace = "com.example.cashbookbd"
    compileSdk {
        // Compose 1.12 (BOM 2026.08) refuses anything older.
        version = release(37)
    }

    // The merged default+tenant resources, built by prepareTenantRes below.
    sourceSets {
        getByName("main") {
            res.srcDir(tenantResDir)
        }
    }

    signingConfigs {
        if (hasReleaseSigning) {
            create("release") {
                storeFile = rootProject.file(keystoreProps.getProperty("storeFile"))
                storePassword = keystoreProps.getProperty("storePassword")
                keyAlias = keystoreProps.getProperty("keyAlias")
                keyPassword = keystoreProps.getProperty("keyPassword")
            }
        }
    }

    defaultConfig {
        // Not the same as `namespace` above, which stays com.example.* because it
        // is the source package for 300-odd files and is invisible outside the
        // build. This is the identity Android and the Play Store key the app on,
        // and it can never change once published.
        applicationId = "com.cashbookbd.app"
        minSdk = 24
        targetSdk = 36
        versionCode = 22
        versionName = "1.0.22"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        // Backend API base URL (single source of truth: `baseUrl` above).
        buildConfigField("String", "BASE_URL", javaStringLiteral(baseUrl))

        // See logoHasWhiteInk above; read by LoginScreen.
        buildConfigField("boolean", "LOGO_HAS_WHITE_INK", logoHasWhiteInk.toString())

        // Local-dev DNS override for NetworkModule's VhostDns: it maps BASE_URL's
        // host to this IP so an emulator/device can reach a ".test" Valet/Herd vhost
        // that only exists in your PC's hosts file. Values:
        //   - Emulator            : "10.0.2.2"  (host machine's localhost)
        //   - Physical device     : your PC's LAN IP, e.g. "192.168.1.50"
        //   - USB + `adb reverse`  : "127.0.0.1"
        // MUST be empty ("") for any real/resolvable domain, otherwise the override
        // hijacks that domain to the IP above. Production uses real DNS => "".
        buildConfigField("String", "LOCAL_HOST_IP", "\"\"")

        // Login prefill: empty by default (release stays empty); debug overrides
        // these from local.properties below. Never hardcode real credentials here.
        buildConfigField("String", "DEV_LOGIN_IDENTIFIER", "\"\"")
        buildConfigField("String", "DEV_LOGIN_PASSWORD", "\"\"")
    }

    buildTypes {
        debug {
            // Local backend (Herd/Valet vhost) reached from the Android emulator.
            // 10.0.2.2 is the emulator's alias for the host machine's localhost;
            // VhostDns maps cashbook_api.test -> 10.0.2.2. Cleartext HTTP to these
            // hosts is allowed by res/xml/network_security_config.xml.
            //
            // For a physical device over WiFi instead, use your PC's LAN IP
            // (e.g. "192.168.1.50") and add that IP to network_security_config.xml.
            // To point debug at production, restore the nibirnirman URL + empty IP.
            buildConfigField("String", "BASE_URL", javaStringLiteral(baseUrl))
            // Only a local ".test" vhost is remapped; a real domain keeps real DNS,
            // or a debug APK on a phone would send my.cashbookbd.com to 10.0.2.2.
            val localIp = if (URI(baseUrl).host.endsWith(".test")) "10.0.2.2" else ""
            buildConfigField("String", "LOCAL_HOST_IP", javaStringLiteral(localIp))

            // Prefill login ONLY in debug, and ONLY if the developer opted in via
            // local.properties. Empty when unset, so a debug build still shows
            // blank fields unless you explicitly add the keys.
            buildConfigField(
                "String", "DEV_LOGIN_IDENTIFIER",
                javaStringLiteral(devLoginProps.getProperty("dev.login.identifier", "")),
            )
            buildConfigField(
                "String", "DEV_LOGIN_PASSWORD",
                javaStringLiteral(devLoginProps.getProperty("dev.login.password", "")),
            )
        }
        release {
            if (hasReleaseSigning) {
                signingConfig = signingConfigs.getByName("release")
            }
            // R8: Play flags obfuscation under 25%. Gson-safe rules in proguard-rules.pro.
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            buildConfigField("String", "BASE_URL", javaStringLiteral(baseUrl))
            // Empty => use real DNS (no vhost override in production).
            buildConfigField("String", "LOCAL_HOST_IP", "\"\"")
            // Never prefill credentials in a release build.
            buildConfigField("String", "DEV_LOGIN_IDENTIFIER", "\"\"")
            buildConfigField("String", "DEV_LOGIN_PASSWORD", "\"\"")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
}

// The tenant resources are a generated source directory, so they must exist
// before anything reads them.
tasks.named("preBuild") { dependsOn(prepareTenantRes) }

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.core)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.androidx.compose.material3.adaptive.navigation.suite)

    // Navigation
    implementation(libs.androidx.navigation.compose)

    // Networking
    implementation(libs.retrofit)
    implementation(libs.retrofit.converter.gson)
    implementation(libs.okhttp.logging.interceptor)
    implementation(libs.kotlinx.coroutines.android)

    // Remote images (the account-menu avatar)
    implementation(libs.coil.compose)

    // "Continue with Google" (Credential Manager)
    implementation(libs.androidx.credentials)
    implementation(libs.androidx.credentials.play.services.auth)
    implementation(libs.googleid)

    // IMEI / serial barcode scanner (Play services' own screen, no camera permission)
    implementation(libs.play.services.code.scanner)

    // Secure token storage
    implementation(libs.androidx.security.crypto)
    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    debugImplementation(libs.androidx.compose.ui.tooling)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
}

// A release without the release key is useless (Play rejects it, and a phone
// refuses it as an update), so say so at build time instead of at upload time.
tasks.matching { it.name == "packageRelease" || it.name == "signReleaseBundle" }
    .configureEach {
        val signed = hasReleaseSigning
        doFirst {
            if (!signed) throw GradleException(
                "Release signing is not configured: keystore.properties (with storeFile, " +
                    "storePassword, keyAlias, keyPassword) and the keystore it names must exist."
            )
        }
    }
