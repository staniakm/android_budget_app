# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

The project rules (test and change committed separately, task tracking, test-first, English-only docs) live in AGENTS.md and are mandatory:

@AGENTS.md

## Subagents and reporting

- Give every subagent `docs/AGENT_BRIEF.md`. It also holds the screen test commands and the server setup for real UI checks.
- A separate UI verifier only for large stages. Haiku for small fixes. Resume an existing agent instead of starting a new one.
- Do not reply to acknowledgements from other sessions. One report after each commit.

## Commands

Build with **JDK 17**; the AGP 7.3 / Kotlin 1.7.10 / Gradle 7.4 stack does not support JDK 21. On this machine the default `JAVA_HOME` points to a JRE, so set it to a full JDK first:

```bash
export JAVA_HOME='C:\Users\Mariusz\.jdks\corretto-17.0.11'

./gradlew :app:compileDebugKotlin               # standard check after code changes
./gradlew :app:testDebugUnitTest                # all JVM unit tests
./gradlew :app:compileDebugAndroidTestKotlin    # compile instrumentation tests (no device needed)
./gradlew :app:lintDebug                        # lint, filtered by app/lint-baseline.xml

# Single unit test class (append .methodName for one method)
./gradlew :app:testDebugUnitTest --tests "com.example.internetapi.ui.viewModel.CategoryViewModelTest"

# Single instrumentation test class (needs an emulator/device; API 35 Medium Phone recommended)
./gradlew :app:connectedDebugAndroidTest \
  -Pandroid.testInstrumentationRunnerArguments.class=com.example.internetapi.ui.MutationFlowsInstrumentationTest
```

Keep the `kapt.jvmargs` exports and `android.experimental.androidTest.useUnifiedTestPlatform=false` in `gradle.properties`; both are toolchain workarounds.

## Architecture

Single-module client for the [homeBudgetKotlinApi](https://github.com/staniakm/homeBudgetKotlinApi) backend. All data comes from the network; there is no local database.

**Layers**, per domain (account, budget, category, invoice, media, shop):

`Activity + composables -> ViewModel -> Repository -> XApiHelper -> XApiService (Retrofit)`

- Each `api/XApiService.kt` holds the Retrofit interface, the `XApiHelper` interface and its `XApiHelperImpl`. A new API needs both the service and the helper registered in `di/AppModule.kt`.
- ViewModels extend `ViewModelDataFunction` and wrap repository calls in `executeLiveDataList` / `executeLiveDataSingle`. Every call returns a **new** `LiveData<Resource<T>>` emitting LOADING, then SUCCESS or ERROR. ViewModels hold no screen state.

**Screen pattern:** each screen is an Activity hosting Compose (Material 1). Queries are created with `remember(refreshKey) { viewModel.getX() }`, so incrementing `refreshKey` reloads. Mutations store the returned LiveData in nullable state. Both are read through `observeResource()`, which is defined in `ui/MainActivity.kt`, and results are handled in `LaunchedEffect`. Calling a ViewModel method directly in a composable body would fire a request on every recomposition.

**Navigation** uses Intents with string-keyed extras. Edit screens receive `Serializable` models and return a `"result"` extra through ActivityResult; read them with `getSerializableCompat` / `getSerializableExtraCompat` (`functions/BundleCompat.kt`).

**Process-wide mutable state** that is not visible in method signatures:

- `global/MonthSelector.month`: month offset (0 = current, negative = past), shared by all screens. `ApiHelperImpl` classes add it to requests, so after changing it a screen must refetch.
- `config/AccountHolder.accounts`: filled only when `AccountActivity` loads, then read by the transfer and change-account dialogs. It is empty if that screen was never opened.
- `constant/Constant.BASE_URL`: set by `MainActivity` from the `hostAddress` preference in `accountSharedPreferences`. Retrofit is a Hilt singleton that reads it once, so changing the host after the first API screen was opened needs a process restart. Launching another Activity directly (as instrumentation tests do) uses `DEFAULT_BASE_URL`.

**Legacy:** `ui/adapters/*` and `res/layout/*_adapter.xml` are RecyclerView leftovers, referenced only by instrumentation tests. Do not extend them for new UI. `AndroidView` is still used in Compose for `DatePicker` and MPAndroidChart.

## Tests

ViewModel tests use hand-written `FakeXApiHelper` classes behind real repositories (no mocking library), with `InstantTaskExecutorRule` and `Dispatchers.setMain`. Adding a method to an `XApiHelper` interface therefore requires updating its fakes in `app/src/test`.
