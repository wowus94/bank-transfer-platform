plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "0.8.0"
}

rootProject.name = "bank-transfer-platform"

include("account-service", "transfer-service", "api-gateway")
