// SPDX-License-Identifier: GPL-3.0-or-later
plugins { kotlin("jvm") }
kotlin { jvmToolchain(17) }
dependencies {
 implementation("com.google.code.gson:gson:2.12.1")
 testImplementation("junit:junit:4.13.2")
}
tasks.test { testLogging { events("passed", "failed", "skipped") } }
