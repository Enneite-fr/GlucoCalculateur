import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
    alias(libs.plugins.kotlin.parcelize)
}

/*
 * Signature de publication : lue dans keystore.properties (à la racine, jamais versionné)
 * ou dans les variables d'environnement (intégration continue). Voir PUBLICATION.md.
 */
val keystoreProperties = Properties().apply {
    val file = rootProject.file("keystore.properties")
    if (file.exists()) file.inputStream().use { load(it) }
}

fun signingValue(property: String, env: String): String? =
    keystoreProperties.getProperty(property) ?: System.getenv(env)

val releaseStoreFile = signingValue("storeFile", "SIGNING_STORE_FILE")

/** Raison pour laquelle la release ne peut pas être signée, ou null si tout est en place. */
val signingProblem: String? = when {
    // Assistant « Generate Signed App Bundle / APK » d'Android Studio : il fournit lui-même la clé.
    project.hasProperty("android.injected.signing.store.file") -> null
    releaseStoreFile.isNullOrBlank() ->
        "keystore.properties est absent (copier keystore.properties.example et le compléter)."
    !rootProject.file(releaseStoreFile).exists() ->
        "clé introuvable : $releaseStoreFile (chemin relatif à la racine du projet)."
    listOf(
        signingValue("storePassword", "SIGNING_STORE_PASSWORD"),
        signingValue("keyAlias", "SIGNING_KEY_ALIAS"),
        signingValue("keyPassword", "SIGNING_KEY_PASSWORD")
    ).any { it.isNullOrBlank() } ->
        "storePassword, keyAlias ou keyPassword est vide dans keystore.properties."
    else -> null
}

android {
    namespace = "com.example.glucocalculateur"
    compileSdk = 36

    defaultConfig {
        applicationId = "fr.enneite.glucocalculateur"
        minSdk = 28
        targetSdk = 36
        // À chaque publication : augmenter versionCode de 1 et ajuster versionName.
        versionCode = 13
        versionName = "1.7.0"

        // Services en attente de confirmation et emplacements des captures : voir gradle.properties.
        listOf("OVH_SANS_CLE" to "ovhSansCle", "LUMO" to "lumo", "EMPLACEMENTS_CAPTURES" to "emplacementsCaptures")
            .forEach { (field, property) ->
                buildConfigField("boolean", field, providers.gradleProperty(property).getOrElse("false").toBoolean().toString())
            }

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    lint {
        disable += listOf("GradleDependency", "ExpiredTargetSdkVersion")
    }

    signingConfigs {
        if (signingProblem == null && !releaseStoreFile.isNullOrBlank()) {
            create("release") {
                storeFile = rootProject.file(releaseStoreFile!!)
                storePassword = signingValue("storePassword", "SIGNING_STORE_PASSWORD")
                keyAlias = signingValue("keyAlias", "SIGNING_KEY_ALIAS")
                keyPassword = signingValue("keyPassword", "SIGNING_KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        debug {
            // La version de développement s'installe à côté de la version publiée.
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
        }
        release {
            signingConfig = signingConfigs.findByName("release")
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }
    bundle {
        // Google Play ne livrerait sinon que les langues du téléphone, et celle choisie dans l'app pourrait manquer.
        language {
            enableSplit = false
        }
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    sourceSets {
        // Schémas Room exportés, utilisés par les tests de migration
        getByName("androidTest").assets.srcDir("$projectDir/schemas")
    }
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

kotlin {
    jvmToolchain(21)
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.materialIconsExtended)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.appcompat)
    
    // Sauvegarde automatique planifiée
    implementation(libs.androidx.work.runtime)

    // Gemini Nano, sur les téléphones compatibles
    implementation(libs.mlkit.genai.prompt)

    // Room
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    testImplementation(libs.junit)
    testImplementation(libs.org.json)
    androidTestImplementation(libs.androidx.room.testing)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
}

// Une release non signée ne s'installe sur aucun téléphone : on échoue avec un message clair
// plutôt que de produire un APK inutilisable.
tasks.matching { it.name == "preReleaseBuild" }.configureEach {
    val problem = signingProblem
    doFirst {
        if (problem != null) throw GradleException("Signature de la release impossible : $problem Voir PUBLICATION.md.")
    }
}
