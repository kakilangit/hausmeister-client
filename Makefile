# `make ci` is what CI runs. It needs a JDK 21 (JAVA_HOME or on PATH), no Android SDK.
GRADLE := ./gradlew --console=plain

.PHONY: help fmt lint test stamp stamp-check ci

help: ## Show the targets
	@grep -E '^[a-z-]+:.*## ' $(MAKEFILE_LIST) | sed 's/:.*## /\t/'

fmt: ## Fix Kotlin style
	$(GRADLE) ktlintFormat

# -Pportability compiles commonMain for a platform without Java, so java.* cannot slip in.
lint: ## Style, detekt with type resolution, and common code without Java
	$(GRADLE) -Pportability ktlintCheck :core:compileKotlinWasmJs :core:detektJvmMain :core:detektJvmTest

test: ## Run the tests
	sh scripts/stamp_test.sh
	$(GRADLE) :core:jvmTest

stamp: ## Write each client's core.stamp
	sh scripts/stamp.sh

stamp-check: ## Fail if a stamp is stale
	sh scripts/stamp.sh --check

ci: stamp-check lint test ## All of the above
