# `make ci` is what CI runs. It needs a JDK 21 (JAVA_HOME or on PATH) and an Android SDK.
# An ANDROID_HOME already set wins over the two usual places.
export ANDROID_HOME ?= $(firstword $(wildcard $(shell brew --prefix 2>/dev/null)/share/android-commandlinetools $(HOME)/Library/Android/sdk))
GRADLE := ./gradlew --console=plain

.PHONY: help fmt lint test screenshots build apk stamp stamp-check ci

help: ## Show the targets
	@grep -E '^[a-z-]+:.*## ' $(MAKEFILE_LIST) | sed 's/:.*## /\t/'

fmt: ## Fix Kotlin style
	$(GRADLE) ktlintFormat

# -Pportability compiles commonMain for a platform without Java, so java.* cannot slip in.
lint: ## Style, detekt, Android lint, and common code without Java
	$(GRADLE) -Pportability ktlintCheck :core:compileKotlinWasmJs :core:detektJvmMain :core:detektJvmTest :android:detekt :android:lintDebug

test: ## Run the tests
	sh scripts/stamp_test.sh
	$(GRADLE) :core:jvmTest :build-logic:test :android:testDebugUnitTest

# The tests draw the pictures. HAUSMEISTER_EVIDENCE, when set, is a folder that gets a copy.
screenshots: ## Render the screens to android/build/screenshots
	$(GRADLE) :android:testDebugUnitTest
	ls android/build/screenshots/*.png
	@if [ -n "$$HAUSMEISTER_EVIDENCE" ]; then mkdir -p "$$HAUSMEISTER_EVIDENCE" && cp android/build/screenshots/*.png "$$HAUSMEISTER_EVIDENCE/"; fi

build: ## Build the debug app
	$(GRADLE) :android:assembleDebug

# Signed with the key in HAUSMEISTER_ANDROID_{KEYSTORE,KEY_ALIAS,STORE_PASSWORD,KEY_PASSWORD}; see android/README.md.
apk: ## Build the minified release APK
	sh scripts/apk.sh

stamp: ## Write each client's core.stamp
	sh scripts/stamp.sh

stamp-check: ## Fail if a stamp is stale
	sh scripts/stamp.sh --check

ci: stamp-check lint test screenshots build ## All of the above
