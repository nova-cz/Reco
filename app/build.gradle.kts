import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.serialization)
}

// Llaves de Supabase: salen de local.properties (no se suben a git).
val localProps = Properties().apply {
    rootProject.file("local.properties").takeIf { it.exists() }?.inputStream()?.use { load(it) }
}

android {
    namespace = "com.fcc.reco"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.fcc.reco"
        minSdk = 26
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"

        buildConfigField("String", "SUPABASE_URL", "\"${localProps.getProperty("SUPABASE_URL", "")}\"")
        // Pon VERIFICACION_REAL=true en local.properties cuando Azure (Microsoft) esté activo en Supabase: hasta entonces
        // la pantalla Verificar estudiante no muestra los botones de Microsoft ni de código por correo.
        buildConfigField("boolean", "VERIFICACION_REAL", localProps.getProperty("VERIFICACION_REAL", "false").trim())
        // Pon SMTP_ACTIVO=true en local.properties cuando Supabase tenga SMTP propio: muestra "¿Olvidaste tu contraseña?".
        buildConfigField("boolean", "SMTP_ACTIVO", localProps.getProperty("SMTP_ACTIVO", "false").trim())
        // Pon GOOGLE_ACTIVO=true en local.properties cuando el proveedor Google esté activo en Supabase.
        buildConfigField("boolean", "GOOGLE_ACTIVO", localProps.getProperty("GOOGLE_ACTIVO", "false").trim())
        buildConfigField("String", "SUPABASE_ANON_KEY", "\"${localProps.getProperty("SUPABASE_ANON_KEY", "")}\"")

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        release {
            optimization {
                enable = false
            }
        }
    }
    buildFeatures {
        viewBinding = true
        buildConfig = true
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
}

kotlin {
    compilerOptions {
        freeCompilerArgs.add("-Xannotation-default-target=param-property")
    }
}

dependencies {
    implementation(libs.androidx.activity.ktx)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.constraintlayout)
    implementation(libs.androidx.core.ktx)
    implementation(libs.material)
    implementation(libs.androidx.navigation.fragment.ktx)
    implementation(libs.androidx.navigation.ui.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.fragment.ktx)
    implementation(libs.androidx.recyclerview)
    implementation(libs.androidx.viewpager2)
    implementation(libs.androidx.browser)
    implementation(libs.androidx.core.splashscreen)
    implementation(libs.kotlinx.coroutines.android)
    implementation(platform(libs.supabase.bom))
    implementation(libs.supabase.auth)
    implementation(libs.supabase.postgrest)
    implementation(libs.supabase.storage)
    implementation(libs.supabase.realtime)
    implementation(libs.ktor.client.okhttp)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.coil)
    implementation(libs.coil.network.okhttp)
    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
}

// CatalogoAssetsTest lee el catálogo directo de assets: si cambia, las pruebas se vuelven a correr.
tasks.withType<Test>().configureEach {
    inputs.dir("src/main/assets").withPathSensitivity(PathSensitivity.RELATIVE)
    inputs.file("../scripts/catalogo/productos.json").withPathSensitivity(PathSensitivity.RELATIVE)
}
