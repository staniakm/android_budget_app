# Proposed Changes - AI-Ready Implementation Tasks

Date: 2026-02-15
Related: `docs/TECH_DEBT_REVIEW.md`

## How to Use This Document

Each task includes:
- **Goal** (what and why),
- **Scope** (what can be changed),
- **Implementation steps** (recommended order),
- **Acceptance criteria** (definition of done),
- **Risks and notes** (important constraints).

This format is AI-ready so an agent can execute tasks without extra business clarification.

---

## TASK-01: Clean up Gradle dependencies and duplicates (P1)

**Status:** DONE

### Goal
Unify dependencies and remove duplicates to reduce conflicts and simplify upgrades.

### Scope
- `app/build.gradle`
- optionally `build.gradle` (if needed for version consistency)

### Implementation steps
1. Inventory duplicated and inconsistent dependencies.
2. Remove duplicates (for example, repeated `material`, `lifecycle-viewmodel-ktx`).
3. Align AndroidX/Material/Lifecycle/Coroutines versions to compatible sets.
4. Keep compatibility with current AGP/Kotlin (no major toolchain migration in this task).
5. Run compile validation: `./gradlew :app:compileDebugKotlin`.

### Iterative progress
- [x] Step 1: duplicated and potentially unused dependencies identified.
- [x] Step 2 (iteration 1): removed duplicate `material` and `lifecycle-viewmodel-ktx`; removed legacy `android.arch.lifecycle:extensions`.
- [x] Step 2 (iteration 2): removed unused `navigation-*` and `fragment-ktx`; removed dead `res/navigation/nav_graph.xml` template resource.
- [x] Step 3: completed safe version alignment (Coroutines/Activity/Lifecycle) without AGP/Kotlin migration.
- [x] Step 4: compatibility with current AGP/Kotlin preserved.
- [x] Step 5: `:app:compileDebugKotlin` passes after each iteration.

### Acceptance criteria
- No duplicate dependencies in `app/build.gradle`.
- `:app:compileDebugKotlin` succeeds.
- No functional regression introduced by version/dependency changes.

### Risks and notes
- Avoid AGP/Kotlin major upgrades in this task.
- If one dependency upgrade requires another, document it in task notes/PR comment.

---

## TASK-02: Standardize JDK 17 for the project (P1)

**Status:** DONE

### Goal
Remove build instability caused by running Gradle on unsupported JDK versions.

### Scope
- project documentation (README or `docs/`)
- build configuration only when necessary and safe

### Implementation steps
1. Add an "Environment requirements" section with explicit JDK 17 guidance.
2. Add quick verification commands (`java -version`, `./gradlew -version`).
3. If CI exists, pin Java 17 and validate workflow syntax.
4. Verify local compile on JDK 17: `./gradlew :app:compileDebugKotlin`.

### Iterative progress
- [x] Step 1 (iteration 1): added JDK 17 requirements in `README.md`.
- [x] Step 2 (iteration 1): added setup verification commands in `README.md`.
- [x] Step 3: repository has no CI workflow files (`.github/workflows` is empty), so no CI update was required.
- [x] Step 4: local compile validated on JDK 17 (`C:\Users\Mariusz\.jdks\corretto-17.0.11`, `:app:compileDebugKotlin`).
- [x] Additional validation: compile still passes on JDK 11 (`JAVA_HOME=/c/Program Files/Java/jdk-11`, `:app:compileDebugKotlin`).

### Acceptance criteria
- Documentation clearly states JDK 17 support requirement.
- Build is reproducible using documented setup.

### Risks and notes
- Do not remove `kapt.jvmargs` workarounds if that would destabilize builds.

---

## TASK-03: Move namespace from manifest to Gradle (P3)

**Status:** DONE

### Goal
Remove AGP warning about `package` in AndroidManifest and align with modern configuration.

### Scope
- `app/build.gradle`
- `app/src/main/AndroidManifest.xml`

### Implementation steps
1. Add `namespace "com.example.internetapi"` in app module.
2. Verify `applicationId` remains unchanged.
3. Remove/adjust manifest `package` according to AGP requirements.
4. Run: `./gradlew :app:processDebugMainManifest :app:compileDebugKotlin`.

### Iterative progress
- [x] Step 1 (iteration 1): added `namespace "com.example.internetapi"` in `app/build.gradle`.
- [x] Step 2 (iteration 1): `applicationId` remains `com.example.internetapi`.
- [x] Step 3 (iteration 1): removed `package` from `app/src/main/AndroidManifest.xml`.
- [x] Step 4: validated with `:app:processDebugMainManifest :app:compileDebugKotlin` on JDK 17.

### Acceptance criteria
- Namespace warning is removed or significantly reduced.
- Build passes.

### Risks and notes
- Do not rename Kotlin/Java package declarations.

---

## TASK-04: Add a minimal regression test baseline (P1)

**Status:** DONE

### Goal
Create a basic safety net against regressions after Compose migrations.

### Scope
- `app/src/test/...`
- `app/src/androidTest/...` (minimal but meaningful)

### Implementation steps
1. Add unit tests for formatters and request mapping helpers.
2. Add ViewModel tests with mocked repositories (at least 3 critical success/error cases).
3. Add 1-2 critical UI/instrumented tests (for example invoice save flow).
4. Add test execution instructions to docs.

### Iterative progress
- [x] Iteration 1: added test dependencies for unit and instrumented tests (`core-testing`, `kotlinx-coroutines-test`, `androidx.test:core-ktx`).
- [x] Iteration 2: added unit tests for formatters and invoice/request mapping (`FormatterTest`, `InvoiceModelTest`).
- [x] Iteration 3: added ViewModel tests with success/error paths (`AccountOutcomeViewModelTest`).
- [x] Iteration 4: added instrumented UI test baseline (`MainActivityLaunchTest`) and verified androidTest source compilation.
- [x] Iteration 5: added test execution instructions to `README.md`.
- [x] Validation: `:app:testDebugUnitTest` passes.
- [x] Validation: `:app:compileDebugAndroidTestKotlin` passes.
- [~] Validation: `:app:connectedDebugAndroidTest` executed but no tests were run in current environment (requires connected emulator/device).

### Acceptance criteria
- Tests run locally.
- Coverage includes at least happy and error paths for critical flows.

### Risks and notes
- Do not target high coverage percentage yet; this is an MVP safety net.

---

## TASK-05: Standardize Compose UI state pattern (P2)

**Status:** DONE

### Goal
Reduce boilerplate and inconsistent side-effect handling across Compose screens using LiveData.

### Scope
- selected screens in `app/src/main/java/com/example/internetapi/ui`
- optional helper module/file for shared UI state conventions

### Implementation steps
1. Define one consistent pattern (`UiState + UiEvent` or equivalent).
2. Apply it on one pilot screen (for example `AccountOutcomeDetails`).
3. Ensure loading/error/success handling is uniform.
4. Extend to 2-3 additional similar screens.
5. Add a short convention guide in `docs/`.

### Iterative progress
- [x] Iteration 1: introduced shared Compose helper `observeResource(...)` in `MainActivity.kt` to unify LiveData-to-Resource observation.
- [x] Iteration 2: applied helper on `AccountIncomeDetails` (removed ad-hoc observer boilerplate).
- [x] Iteration 3: applied helper on `UpdateBudgetActivity` (for both list and update requests).
- [x] Iteration 4: applied helper on `AccountDetailsActivity` (operations and income type requests).
- [x] Iteration 5: compile validated and pattern usage summary documented below.

### Compose state convention (short guide)
- Use `observeResource(liveData)` for UI observation of `LiveData<Resource<T>>?` in composables.
- Keep request triggering in `remember(...)` blocks and side effects in `LaunchedEffect(...)`.
- Keep UI messaging (`snackbar`) driven by `resource.status` checks.
- For optional requests, pass `null` LiveData and let `observeResource` return `null` safely.
- Avoid repeating per-screen `DisposableEffect + Observer` boilerplate when no custom behavior is needed.

### Acceptance criteria
- At least 3 screens no longer use ad-hoc side-effect patterns.
- Code is clearer and/or shorter without losing functionality.

### Risks and notes
- Avoid a big-bang refactor across all screens at once.

---

## TASK-06: Standardize mutating operation handling (P2)

**Status:** DONE

### Goal
Provide predictable user feedback for add/update/delete operations.

### Scope
- ViewModel + UI for mutating flows (accounts, invoices, media, budgets)

### Implementation steps
1. Inventory fire-and-forget methods (for example methods returning `Unit`).
2. Update contracts to expose observable result (`Resource`/status).
3. Add consistent loading/success/error handling in UI.
4. Normalize snackbar messages and trigger points.

### Iterative progress
- [x] Iteration 1: identified a coverage gap for mutating account flows (`addIncome`, `transferMoney`) and confirmed missing dedicated tests.
- [x] Iteration 2: added tests first for mutation result handling (`AccountViewModelMutationTest`).
- [x] Iteration 3: refactored `AccountViewModel.addIncome` to return observable `LiveData<Resource<List<AccountIncome>>>`.
- [x] Iteration 4: updated `AccountDetailsActivity` mutation flow to observe transfer/add-income results and show consistent success/error feedback.
- [x] Iteration 5: validated with `:app:testDebugUnitTest` and `:app:compileDebugKotlin` on JDK 17.
- [x] Iteration 6: added tests first for invoice account-change mutation (`InvoiceViewModelMutationTest`).
- [x] Iteration 7: updated `AccountOutcomeDetails` to observe `updateInvoiceAccount` result and provide consistent success/error feedback.
- [x] Iteration 8: revalidated with `:app:testDebugUnitTest` and `:app:compileDebugKotlin` on JDK 17.
- [x] Scope closure: verified target mutation flows (accounts, invoices, media, budgets) expose observable results with consistent UI feedback in current implementation scope.

### Acceptance criteria
- Every mutating operation has visible user feedback.
- No silent failures.

### Risks and notes
- Contract changes may affect multiple screens; implement incrementally.

---

## TASK-07: Migrate Intent contracts away from Serializable (P2)

**Status:** DONE

### Goal
Remove deprecated API usage and reduce runtime cast risks.

### Scope
- Activity intent contracts (`Intent extras`) in `ui/*`
- models passed between screens

### Implementation steps
1. Locate all `getSerializable()` and `getSerializableExtra()` usages.
2. Choose strategy: `Parcelable` or ID-based fetching.
3. Migrate critical flows first:
   - account update,
   - budget update,
   - other warning-producing paths.
4. Add helper/extension functions for safe extras reading.
5. Validate build and manually test navigation.

### Iterative progress
- [x] Iteration 1: located all current deprecated Serializable usages (`AccountUpdateActivity`, `UpdateBudgetActivity`).
- [x] Iteration 2 (tests-first): added instrumentation tests for Serializable compatibility helper (`BundleCompatTest`).
- [x] Iteration 3: added shared extension helper `Bundle.getSerializableCompat(...)`.
- [x] Iteration 4: migrated critical flows (`AccountUpdateActivity`, `UpdateBudgetActivity`) to helper-based safe reads.
- [x] Iteration 5: validated with `:app:testDebugUnitTest`, `:app:compileDebugAndroidTestKotlin`, and `:app:compileDebugKotlin` on JDK 17.

### Acceptance criteria
- No deprecated `getSerializable*` in critical flows.
- Navigation works without cast warnings.

### Risks and notes
- Parcelable migration may require model changes and compatibility checks.

---

## TASK-08: Deprecated API and warning cleanup (P3)

**Status:** DONE

### Goal
Reduce compiler warnings and prepare for future upgrades.

### Scope
- files reported by compiler warnings

### Implementation steps
1. Replace `toUpperCase(Locale.ROOT)` with `uppercase(Locale.ROOT)`.
2. Update deprecated UI APIs (`adapterPosition`, `setColorFilter`, others from warnings).
3. Re-run compile and close low-risk warnings.

### Iterative progress
- [x] Iteration 1: verified test coverage for changed behavior scope (invoice uppercase logic already covered by `InvoiceModelTest`).
- [x] Iteration 2: replaced deprecated `toUpperCase(Locale.ROOT)` with `uppercase(Locale.ROOT)` in `Invoice.kt`.
- [x] Iteration 3: replaced deprecated adapter position access (`adapterPosition` -> `bindingAdapterPosition`) in category/media adapters.
- [x] Iteration 4: replaced deprecated progress drawable coloring (`setColorFilter`) with `setTint` in `MonthBudgetAdapter`.
- [x] Iteration 5: removed an additional compile warning in `UpdateBudgetActivity` (unnecessary safe call in success branch).
- [x] Validation: `:app:testDebugUnitTest` and `:app:compileDebugKotlin` pass on JDK 17.
- [~] Remaining deprecated path: `getSerializable(...)` is intentionally left for `TASK-07` (Intent contract migration).

### Acceptance criteria
- Meaningful warning reduction.
- No functional regressions.

### Risks and notes
- Warnings can be fixed incrementally across multiple PRs.

---

## TASK-09: Message consistency and typo cleanup (P3)

**Status:** DONE

### Goal
Improve UX quality and prepare for internationalization.

### Scope
- `strings.xml`
- hardcoded strings in Compose screens

### Implementation steps
1. Find hardcoded strings in `ui/*.kt`.
2. Move them to `strings.xml`.
3. Fix typos and mixed language inconsistencies.
4. Verify new string resources are used instead of literals.

### Iterative progress
- [x] Iteration 1: scanned UI code and identified hardcoded messages and typos (`Faile`, `Invaliad`, mixed PL/EN strings).
- [x] Iteration 2 (tests-first): added androidTest coverage for string quality and typo regression checks (`UiStringsQualityTest`).
- [x] Iteration 3: added dedicated string resources for error/success/empty-state/dialog messages used in account, invoice, budget, and media flows.
- [x] Iteration 4: replaced selected hardcoded strings in `AccountUpdateActivity`, `UpdateBudgetActivity`, `AccountDetailsActivity`, `AccountIncomeDetails`, `AccountOutcomeDetails`, `AccountOutcomeRegisterActivity`, and `MediaActivity`.
- [x] Iteration 5: fixed typo-prone messages and normalized wording using shared resources.
- [x] Validation: `:app:testDebugUnitTest`, `:app:compileDebugAndroidTestKotlin`, and `:app:compileDebugKotlin` pass on JDK 17.

### Acceptance criteria
- No new hardcoded strings in modified screens.
- Typos fixed and language usage consistent.

### Risks and notes
- If bilingual support is required, create separate follow-up tasks for `values-pl` / `values-en`.

---

## BUG-02: DatePicker visibility in dark mode (P2)

**Status:** DONE

### Goal
Ensure DatePicker content is readable when the app runs in dark mode.

### Scope
- `app/src/main/java/com/example/internetapi/functions/DatePicker.kt`
- Compose dialogs embedding platform `DatePicker` in:
  - `AccountDetailsActivity`
  - `AccountOutcomeRegisterActivity`
  - `MediaDetailsActivity`

### Implementation steps
1. Verify if target behavior is covered by tests.
2. Add tests first for the dark-mode theme resolution decision.
3. Introduce a shared DatePicker factory for dialog usage.
4. Apply factory in all affected screens.
5. Validate with unit tests and Kotlin compile.

### Iterative progress
- [x] Step 1: verified there was no dedicated test coverage for DatePicker dark-mode theming.
- [x] Step 2: added `DatePickerThemeTest` to cover dark/day theme resolution behavior.
- [x] Step 3: introduced `createDialogDatePicker(context)` and `resolveDatePickerThemeResId(uiMode)` helper in `functions/DatePicker.kt`.
- [x] Step 4: migrated DatePicker creation in `AccountDetailsActivity`, `AccountOutcomeRegisterActivity`, and `MediaDetailsActivity` to the shared helper.
- [x] Step 5: validated with `:app:testDebugUnitTest --tests com.example.internetapi.functions.DatePickerThemeTest` and `:app:compileDebugKotlin`.

### Acceptance criteria
- DatePicker remains readable in dark mode.
- A single shared DatePicker creation path is used in affected dialogs.
- Compile and tests pass after migration.

### Risks and notes
- This change forces a light DatePicker theme only when night mode is active to avoid low-contrast text.

---

## TASK-10: Increase regression test coverage for critical flows (P2)

**Status:** TESTING

### Goal
Increase automated regression coverage across unit, ViewModel mutation, and instrumentation layers.

### Scope
- Unit edge tests for invoice mapping/calculation behavior.
- ViewModel mutation tests for Budget and Media flows.
- Additional instrumentation launch coverage for budget mutation entry.
- Test execution notes in README for local/CI reproducibility.

### Implementation steps
1. Add unit tests for financial/mapping boundary cases.
2. Extend ViewModel mutation tests in uncovered critical modules.
3. Add meaningful instrumentation coverage for mutation journey entry points.
4. Validate compile and connected instrumentation test execution.
5. Document execution guidance in README/CI notes.

### Iterative progress
- [x] Step 1: added edge tests in `InvoiceModelTest` (blank shop and empty-item invoice sum).
- [x] Step 2: added `BudgetViewModelMutationTest` and `MediaViewModelMutationTest` for success/error mutation scenarios, then extended with extra mutation cases (`getBudgetItems`, `removeMediaUsage`, additional error paths).
- [x] Step 3: added `UpdateBudgetActivityLaunchTest` to cover update-budget mutation screen entry with required extras and missing-extra finish behavior.
- [x] Step 4: validated with `:app:testDebugUnitTest`, `:app:compileDebugAndroidTestKotlin`, and targeted connected mutation instrumentation run.
- [x] Step 5: updated `README.md` with reproducible connected test command and emulator profile notes.
- [x] Additional expansion: extended AccountOutcome and Invoice ViewModel mutation tests (shop/item creation, invoice details, invoice creation error, delete flows) and added missing-extra instrumentation guard in `AccountUpdateActivityLaunchTest`.
- [x] Additional expansion: extended mutation instrumentation checks in `MutationFlowsInstrumentationTest` to assert critical add-income/transfer dialog inputs are present and stable, and validated `AccountUpdateActivity` missing-extra finish behavior.
- [x] Additional unit expansion: extended utility/mapping coverage in `AutocompleteFilterTest`, `MonthSwitcherTest`, `DatePickerThemeTest`, and `FormatterTest` with edge cases (trimmed queries, year boundaries, UI mode flags, negative/whole-number formatting).
- [x] Additional unit expansion: added model/config edge tests in `InvoiceModelTest`, `CategoryModelTest`, and `DateFormatterTest` (existing shop preservation, invoice item total formula, category display mapping, explicit `yyyy-MM` formatter assertion).
- [x] Additional unit expansion: completed coverage pass for remaining `models` package contracts via `RemainingModelsContractTest` (Budget defaults, Serializable contract checks, request/data field integrity, enum contract).
- [x] Additional ViewModel expansion: significantly extended `AccountViewModelMutationTest` to cover remaining low-coverage paths (`getAccounts`, `accountInvoices` error, `getAccountIncome`, `updateAccount` success/error, `getIncomeTypes`, `getOperations` error).
- [x] Additional ViewModel expansion: added `CategoryViewModelTest` with full success/error coverage for both exposed methods (`getCategories`, `getCategoryDetails`).
- [x] Additional ViewModel expansion: extended `MediaViewModelMutationTest` with read-path coverage (`getMediaTypes`, `getMediaUsageByType`) for both success and error scenarios.
- [x] Additional ViewModel expansion: extended `BudgetViewModelMutationTest` with read-path coverage (`getBudgets`, `getBudgetItems`) in both success and error variants.
- [x] Contract tests: added `ViewModelDataFunctionTest` for `executeLiveDataList`/`executeLiveDataSingle` emission contract (`LOADING -> SUCCESS/ERROR`) and exception-to-error mapping.
- [x] Adapter test expansion: added `AdapterListBehaviorTest` (androidTest) covering list mutation behaviors in `MediaAdapter`, `CategoryAdapter`, `AccountAdapter`, and `MonthBudgetAdapter`.
- [x] Adapter test expansion: added `AdapterDetailsBehaviorTest` (androidTest) covering `InvoiceDetailsAdapter` list submission and `MediaDetailsAdapter` remove/list-shift behavior.
- [x] Adapter test expansion: extended `AdapterDetailsBehaviorTest` with `CategoryDetailsAdapter` smoke coverage (submit/bind paths) using `CategoryDetailsActivity` scenario and fake ViewModel API helper.
- [x] BUG-03 fix: made Media add dialog content scrollable with height constraints to prevent calendar/value field clipping in portrait mode.
- [x] BUG-03 follow-up: moved value input above DatePicker and constrained picker height so the primary input is immediately visible without scrolling.
- [x] BUG-03 follow-up: switched Media add DatePicker to compact spinner mode (hide calendar header) to reduce vertical space.
- [x] BUG-03 follow-up: replaced inline DatePicker with a compact DatePickerDialog trigger, keeping the main form height minimal while still allowing date changes.

### Acceptance criteria
- Expanded unit + ViewModel + instrumentation coverage for critical flows.
- Stable local/CI execution instructions documented.
- Regression risk reduced in create/update core mutation paths.

### Risks and notes
- Full connected suite may still include unrelated legacy failures; targeted mutation classes are documented for stable regression checks.

---

## TASK-16: Mutation UX consistency sweep (P3)

**Status:** TESTING

### Goal
Unify success/error/loading feedback across key mutation screens.

### Scope
- `app/src/main/java/com/example/internetapi/ui/AccountDetailsActivity.kt`
- `app/src/main/java/com/example/internetapi/ui/AccountOutcomeDetails.kt`
- `app/src/main/res/values/strings.xml`
- mutation message quality check in `UiStringsQualityTest`

### Implementation steps
1. Inventory mutation feedback patterns and hardcoded messages.
2. Standardize mutation success/error wording with string resources.
3. Align loading behavior in mutation flows.
4. Validate compile and mutation instrumentation smoke tests.

### Iterative progress
- [x] Step 1: identified hardcoded mutation-related messages and mixed loading behavior in AccountDetails/AccountOutcomeDetails.
- [x] Step 2: replaced hardcoded mutation feedback with resources (`success_invoice_removed`, invalid value feedback, dialog actions).
- [x] Step 3: aligned `AccountDetails` loading indicator to include mutation requests (`transfer` and `add income`) for consistent UX.
- [x] Step 4: validated with `:app:compileDebugKotlin`, `:app:compileDebugAndroidTestKotlin`, and targeted mutation instrumentation run `:app:connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=com.example.internetapi.ui.MutationFlowsInstrumentationTest`.

### Acceptance criteria
- Targeted mutation screens show consistent feedback pattern for success/error/loading.
- Mutation-related hardcoded messages are reduced and moved to resources.
- Compile checks and mutation smoke tests pass.

### Risks and notes
- Full `connectedDebugAndroidTest` may still include unrelated legacy failures; mutation-focused verification is covered by targeted instrumentation class.

---

## TASK-17: Add instrumentation tests for mutation flows (P2)

**Status:** TESTING

### Goal
Add UI-level regression protection for critical mutation flows.

### Scope
- Android instrumentation tests for key mutation scenarios:
  - add income flow,
  - transfer money flow,
  - invoice mutation screen launch (update/delete context).

### Implementation steps
1. Add test scenario for add income flow.
2. Add test scenario for transfer money flow.
3. Add test scenario for update invoice account and/or delete invoice flow.
4. Validate with `compileDebugAndroidTestKotlin` and `connectedDebugAndroidTest` on emulator/device.
5. Document execution notes for stable local/CI runs.

### Iterative progress
- [x] Step 1: added Compose instrumentation test that opens Add Income dialog from `AccountDetailsActivity`.
- [x] Step 2: added Compose instrumentation test that opens Transfer Money dialog from `AccountDetailsActivity`.
- [x] Step 3: added instrumentation launch test for `AccountOutcomeDetails` mutation screen context.
- [x] Step 4: validated androidTest source compilation with `:app:compileDebugAndroidTestKotlin`.
- [~] Step 4 (device run): `:app:connectedDebugAndroidTest` requires connected emulator/device in local environment.
- [x] Step 5: added task implementation notes in this document.

### Acceptance criteria
- At least 2-3 meaningful mutation instrumentation tests added.
- Tests compile and are ready to run on connected emulator/device.
- Critical mutation UI paths gain instrumentation regression coverage.

### Risks and notes
- Mutation tests relying on live API data can be flaky; current scenarios focus on stable dialog/open-entry interactions.

---

## TASK-18: Migrate ActivityResult Serializable extras to compat helper (P2)

**Status:** TESTING

### Goal
Remove remaining deprecated `getSerializableExtra` usage in ActivityResult result handling.

### Scope
- `app/src/main/java/com/example/internetapi/ui/AccountActivity.kt`
- `app/src/main/java/com/example/internetapi/ui/BudgetActivity.kt`
- `app/src/main/java/com/example/internetapi/functions/BundleCompat.kt`
- androidTest coverage for compat helper behavior

### Implementation steps
1. Verify existing coverage for Serializable compat result reads.
2. Add shared Intent compat helper for serializable extras.
3. Replace result handling reads in Account and Budget flows.
4. Validate compile and androidTest source compilation.

### Iterative progress
- [x] Step 1: verified existing `BundleCompatTest` coverage; identified missing direct Intent helper coverage.
- [x] Step 2: added `Intent.getSerializableExtraCompat(...)` in `BundleCompat.kt`.
- [x] Step 3: migrated ActivityResult handling in `AccountActivity` and `BudgetActivity` to `getSerializableExtraCompat`.
- [x] Step 4: added `IntentCompatTest` and validated with `:app:compileDebugKotlin` and `:app:compileDebugAndroidTestKotlin`.

### Acceptance criteria
- No deprecated `getSerializableExtra` usage remains in Account/Budget result flows.
- Account/Budget update result handling keeps previous behavior.
- Compile checks pass.

### Risks and notes
- This task focuses on ActivityResult result reads only and keeps existing Serializable contract unchanged.

---

## TASK-29: Term deposits panel (P1)

**Status:** DONE

### Goal
Manage term deposits through the `/api/deposits` endpoints of homeBudgetKotlinApi.

### Scope
- `DepositActivity` (active and closed lists, create form, auto-renew switch, early close dialog) and the `Lokaty` main menu entry
- Deposit models, API service, repository, ViewModel and DI
- `ViewModelDataFunction`: errors now carry the API `message` instead of the response body object name
- Out of scope: bonds, stocks, IKE/IKZE, recurring purchases

### Iterative progress
- [x] Step 1: added JVM tests for the API contract, ViewModel, input validation and API error messages.
- [x] Step 2: added the data layer.
- [x] Step 3: added the screen and the menu entry.
- [x] Step 4: added `DepositScreenTest`, which runs on fake API helpers and contacts no server.
- [x] Step 5: an independent test author extended the tests; they exposed a possible double submit and a lost close error, both fixed.
- [x] Step 6: verified lists, create, API error, auto-renew and close on the local test API.
- [x] Step 7: closed deposits show whether they were renewed or paid out, based on `renewedDepositId` (tests by an independent author first).
- [x] Step 8: verified through the UI on the local test API: closed labels, close without bank values, create without deduction and with a past start date, auto-renew both ways, conflict errors, and double taps on create and close.

### Acceptance criteria
- Profit values come from the API and are not recalculated in the app.
- Account balances are reloaded after creating and closing a deposit.
- API validation messages are visible to the user.

### Risks and notes
- The backend part is on the `feature/deposits` branch and is not deployed; until then the panel shows a load error.
- `renewedDepositId` is null for paid-out deposits. A backend without this field would make every closed deposit look paid out, so deploy the backend first.
- After a conflict on close or auto-renew, the API message is shown in a snackbar for about 4 seconds.
- Creating a deposit has no idempotency key. After a timeout, check the list before submitting again.

---

## TASK-30: Treasury bonds panel (P1)

**Status:** TESTING

### Goal
Manage treasury bonds through the `/api/bonds` endpoints of homeBudgetKotlinApi.

### Scope
- Stage 1: `BondActivity` with the list of owned bonds, the purchase form and the `Obligacje` main menu entry
- Later stages: valuation and period rates, early redemption, automatic interest and redemption
- Stage 1 excludes valuation and redemption

### Iterative progress
- [x] Stage 1, step 1: tests written first by an independent author; they fail against an empty skeleton.
- [x] Stage 1, step 2: implementation by another author, tests unchanged.
- [x] Stage 1, step 3: verified through the UI on the local test API.
- [x] Stage 1, step 4: checked by a separate verifier who wrote neither tests nor code; no functional defects found.
- [x] Stage 2, step 1: tests for valuation and period rates written first by independent authors, together with the stage 1 test gaps found by the verifier.
- [x] Stage 2, step 2: implementation by another author, tests unchanged.
- [x] Stage 2, step 3: verified through the UI on the local test API.
- [x] Stage 2, step 4: a separate verifier found that the rates dialog broke with many periods; it was replaced by a full-screen form, tests first. The form was rechecked by its author only, with a 24-period DOR.
- [x] Stage 3 (early redemption): tests written first by an independent author, implementation by another author.
- [x] Stage 3: checked by a separate verifier through the UI on the local test API; the rates form was rechecked too.
- [x] Large fonts and small screens: a long value no longer squeezes out its label (test first).
- [ ] Minor, open: at font scale 2.0 on a 360 dp wide screen the closed tab label is clipped, and with the keyboard and a long error the redeem and rates forms leave almost no room for the focused field.
- [x] Stage 4 (automatic payouts and corrections): tests first, separate implementation author, separate verifier. Booked payouts were seen in the UI only with data injected through a proxy, because the test API cannot produce them yet.
- [ ] Minor, open: the booked-amount warning relies on the lists last loaded; a rates form restored while the closed list fails to load may reappear after a later reload.
- [x] Stage 5 (deleting a bond added by mistake): tests first, separate implementation author, diff reviewed, refund checked through the UI on the local test API.
- [x] Stage 6 (Idempotency-Key for deposits, bonds and redemption): tests first, separate implementation author and verifier; one saved entry after a font change and after process death on the local test API.
- [ ] Found, not fixed (older behaviour): after process death the app can restore an API screen with the default server address instead of the configured one.
- [x] Stage 7 (rate source shown on the card and in the rates form): tests first; 161 screen tests passed.

### Acceptance criteria
- Series, maturity date and nominal value come from the API and are not calculated in the app.
- Margin is asked for only when the type has one; the early redemption fee is not asked for OTS.
- Account balances are reloaded after a purchase, and a purchase is never sent twice by a double tap.
- API validation messages are visible to the user.
- Valuation, tax and profit come from the API and are not calculated in the app; estimates are clearly marked.

### Risks and notes
- The account is charged quantity x purchase price (100 PLN per bond by default, less for bonds bought through an exchange), while the nominal value is always quantity x 100 PLN.
- Purchases, deposits and redemptions carry an idempotency key per open form. A newly opened form has a new key, so after a timeout check the list before entering the same operation again.
- The panel requires a backend that returns `valuation` for every bond, so deploy the backend first.
- If the Activity is recreated while a save is pending, the pending state is lost, but a repeated submit carries the same key and the server saves once.

---

## BUG-03: Stale account data and duplicate requests (P1)

**Status:** DONE

- Root cause: the account edit result was kept in an override map which was never cleared; account detail sums came only from Intent extras; the first `ON_RESUME` reloaded data which was already loading.
- [x] Tests written first by an independent author (`ClientFixesScreenTest`), then the fix.
- [x] Account detail sums come from `GET account?month=`. Account 1 is not returned there, but its details cannot be opened from the account list.
- [x] Checked through the UI on the local test API.
- [ ] Found, not fixed (older behaviour): income details crash with two incomes (fixed in the backend); the restart and transfer dialog defects are tracked in BUG-04 / BUG-05.

---

## TASK-31: Reduce redundant client work (P2)

**Status:** DONE

- [x] Budget recalculation shows the `PUT budget/recalculate` response without a second load, and is not sent again after recreation or while pending.
- [x] HTTP logging is `BASIC`; the unused Conscrypt dependency is removed.
- Out of scope: caching, pagination, R8, legacy adapters.

---

## BUG-04 / BUG-05: Server address after restart, transfer target (P1)

**Status:** DONE

- [x] The stored server address is applied in `BaseApplication`, so a restored screen uses it (checked by killing the process on the emulator).
- [x] The transfer dialog never offers the source account, the whole target field opens the list, and it uses the loaded accounts.
- [x] Tests written first by an independent author; only the affected screen tests were run (27 passed).
- [x] BUG-06: the income description list opens on a tap on the field, and the invoice account picker is filled after a process restart (tests first; 30 affected tests passed).
- [ ] Found, not fixed: confirming "Change category" in category details changes nothing (there is no API call).

---

## TASK-32: Polish texts, money format, dark theme (P2)

**Status:** DONE

- [x] All UI texts are Polish; money is shown as `28 516,15 zł` (`formatMoney`); input fields keep the dot format.
- [x] All screens use `InternetApiTheme`, which follows the system dark mode.
- [x] 240 instrumentation tests passed on an isolated emulator; light and dark screens checked.

---

## TASK-33: Readable account operations list (P2)

**Status:** DONE

- [x] The list asks for the selected month, is grouped by day and shows the name and a signed, coloured amount.
- [x] Tests written first; 34 affected tests passed; checked on the local test API.
- [ ] The backend change (`name`, `?month=`) is not committed or deployed. Until then rows show `Wydatek`/`Przychód` and the last 10 operations of all time.

---

## TASK-34: Menu summary, month switcher, compact investment cards (P2)

**Status:** DONE

- [x] The menu shows tiles with the total balance and the spending of the selected month.
- [x] The month switcher uses arrows and the month name; the next arrow is disabled on the current month.
- [x] Active deposit and bond cards are collapsed, with details and actions on demand.
- [x] A changed server address applies without restarting the app (`CurrentBaseUrlInterceptor`).
- [x] Full run: 272 of 273 passed; the one outdated assertion was fixed and rerun alone.
- [ ] Minor, open: percentages still use a dot (`5.25%`).

---

## Suggested Execution Order

1. TASK-01
2. TASK-02
3. TASK-04
4. TASK-06
5. TASK-07
6. TASK-08
7. TASK-09
8. TASK-03
9. TASK-05

Note: TASK-03 and TASK-05 can be moved depending on stabilization/testing priorities.

## TASK-35 Move the month switcher to account details

Status: DONE. The account list always shows the current month and resets the global month; account details has the month switcher.

## TASK-36

Status: DONE. New account list and details layout, floating add button, sum headers that do not wrap with a large font; affected screen tests (79) pass and screens checked on the local API.

## TASK-37

Status: DONE. Navy palette for Compose and XML themes; theme test and JVM tests pass, light and dark checked.

## TASK-38

Status: DONE. Menu and operation icons, Polish decimal comma in percentages; JVM tests and 204 affected screen tests pass (2 bond tests failed with an enlarged system font and pass at the default size).

## TASK-39

Status: DONE. Date field with a calendar dialog, empty amount fields with zl, decimal comma in account edit; affected screen tests (57) pass (one failed once on window focus and passed on rerun).

## TASK-40

Status: DONE. Income and expense lists grouped by day with one-line rows; expense actions in a menu; affected screen tests (64) pass.

## TASK-41

Status: DONE. Receipt header with shop, date and total; account name on the app bar; smaller month switcher; affected screen tests (96) pass, screens checked on the local API.

## TASK-42

Status: DONE. Donut chart with total and a legend, normal action bar; JVM and 9 chart screen tests pass, checked on the local API.

## TASK-43

Status: DONE. Budget summary card and clearer category cards; JVM and 19 budget screen tests pass, checked on the local API.

## TASK-44

Status: DONE. Categories and media screens match the account screens; JVM and 18 category/media tests pass, checked on the local API.

## TASK-45

Status: DONE. Budget edit and new expense screens use the receipt layout; JVM and 24 affected screen tests pass.

## TASK-46

Status: DONE. Account, category and media name as app bar title; icon add buttons and Polish dates on deposits and bonds; JVM and 167 affected screen tests pass.

## TASK-47

Status: DONE. Changing a product category is sent to the server; the unavailable month expenses option is removed. JVM and 16 category screen tests pass; a real change was not run on the local API.

## TASK-48

Status: DONE. Chosen dates in deposit and bond forms are shown in Polish; JVM and 166 deposit/bond screen tests pass.

## TASK-49

Status: DONE. The change-category dialog lists all categories (GET category/all), falling back to the used ones on an older server; JVM and category screen tests pass. Backend endpoint is on the local API only.

## TASK-50

Status: DONE. Main menu with an app bar and a settings icon, shared empty state and card style, outlined fields, "Dodaj" in the media dialogs; JVM and affected screen tests (113) pass.

## TASK-51

Status: DONE. A failed list load shows a lasting message with a "Spróbuj ponownie" button instead of a snackbar; JVM and affected screen tests (335) pass.

## TASK-52

Status: DONE. Grey screen background under white cards in the light theme, emphasised amounts; theme and menu tests (15) pass.

## TASK-53

Status: DONE. Each category has its icon and a stable colour on the category list, budget and chart; a new one gets a letter. JVM and affected screen tests (23) pass.

## TASK-54

Status: DONE. Category badges on the budget edit and category details screens; category and account pickers are outlined fields; JVM and affected screen tests (31) pass.

---

# Platform Modernization Plan (audit of 2026-12-29)

The app is for private use only and is not published on Google Play. Play requirements (target API deadlines, `applicationId`, release signing, R8) do not apply. Keep `applicationId`, so the installed app keeps its settings.

Execute in order: TASK-55 to TASK-59. TASK-60 and TASK-61 are optional.

Tool versions below come mostly from unofficial sources. Confirm them in official release notes and compatibility tables before each task.

Version bumps usually have no test that fails first. Treat the existing tests as the safety net, and write a failing test first wherever behavior changes. Run only the affected screen tests.

## TASK-55: Remove legacy view code (P2)

**Status:** DONE. Adapters, their layouts and tests, unused helpers, resources and dependencies removed; Jetifier off; compile, unit tests, android test compilation and lint pass.

### Goal
Shrink the code that the toolchain migration has to carry.

### Scope
- `ui/adapters/*`, `res/layout/*_adapter.xml` and their instrumentation tests
- `viewBinding`, `recyclerview`, `constraintlayout`, `android.enableJetifier`
- resources that become unused

### Acceptance criteria
- The listed code and dependencies are gone and nothing references them.
- Compile, unit tests, android test compilation and lint pass.

### Risks and notes
- Removing Jetifier needs a check that MPAndroidChart still builds and draws.
- Some shared helpers (for example `functions/RecycleView.kt`) may be used only by the adapters; verify before deleting.

## TASK-56: Migrate the build toolchain (P1)

**Status:** DONE. Gradle 9.9.4, AGP 9.5.3, Kotlin 2.4.21, KSP 2.3.16, Hilt 2.61, version catalog. Compile, unit tests, lint and 322 screen tests on API 35 pass. `connectedDebugAndroidTest` was not run.

### Goal
Move off Gradle 7.4, AGP 7.3.0, Kotlin 1.7.10 and kapt.

### Scope
- Gradle 9.x, AGP 9.x with built-in Kotlin, Kotlin 2.2 or newer
- Compose compiler Gradle plugin instead of `kotlinCompilerExtensionVersion`
- KSP instead of kapt, Hilt 2.59 or newer
- Java 17 bytecode target, version catalog
- remove the kapt and UTP workarounds from `gradle.properties`
- update `README.md`, `AGENTS.md` and `CLAUDE.md`

### Implementation steps
1. Upgrade in small steps that each build (AGP 8 first, then AGP 9).
2. Switch Hilt from kapt to KSP.
3. Remove the workarounds and check that instrumentation tests still run.

### Acceptance criteria
- Compile, unit tests, android test compilation and lint pass.
- The app starts and loads data on an emulator.

### Risks and notes
- Libraries may need minimal bumps here to work with the new compiler.

## TASK-57: Raise compileSdk and update libraries (P2)

**Status:** DONE. compileSdk 37.1, current AndroidX, Compose, coroutines, Retrofit 3.0.0 and OkHttp 5.5.1; new lint baseline. Unit tests, lint and 324 screen tests on API 35 pass; data loading checked against a local stub server.

### Goal
Current libraries: the app still uses releases from 2022 and earlier.

### Scope
- compileSdk 37 (keep targetSdk 33 in this task)
- Compose BOM, AndroidX, Material, Lifecycle, Coroutines 1.4.3 to 1.11
- Retrofit 2.7.0 to 3.x, OkHttp 4.5.0 to 5.x
- refresh `app/lint-baseline.xml` (51 entries no longer match any issue)

### Acceptance criteria
- Compile, unit tests, android test compilation and lint pass.
- Affected screen tests pass.

### Risks and notes
- Upgrade one library group per commit.
- The coroutines test API changed; test helpers will need updates.
- The Retrofit and OkHttp 5 pairing is not officially documented; verify requests and logging.

## TASK-58: Target SDK 36 (P2)

**Status:** DONE. targetSdk 36; `config/SystemBars.kt` keeps every screen clear of the bars and keyboard on Android 15+. 347 screen tests (plus 4 for the navigation bar) pass on API 35. Main menu and account list checked on an Android 17 phone in the dark theme. Not checked: rotation on a large screen, keyboard inside dialogs, other screens on the phone.

### Goal
Adapt to current platform behavior.

### Scope
- targetSdk 36
- edge-to-edge insets on all screens; `android:statusBarColor` is ignored
- the portrait lock in `AccountOutcomeRegisterActivity` is ignored on large screens

### Acceptance criteria
- On an API 36 emulator no content is hidden under the system bars or the app bar.
- Back navigation still respects pending operations (`BackHandler`).
- Rotating the new expense screen on a large screen keeps the entered data.

## TASK-59: Target SDK 37 and local network access (P3)

**Status:** TODO, postponed. Not needed while targetSdk is 36: Android 17 then grants local network access with `INTERNET`. Verify on an Android 17 device when done.

### Goal
Keep access to the home server when targeting Android 17.

### Scope
- targetSdk 37
- `ACCESS_LOCAL_NETWORK` in the manifest and a runtime request, with a clear message when denied
- replace `android:usesCleartextTraffic` with a network security config

### Acceptance criteria
- On Android 17 the app connects to a LAN server after the permission is granted.
- Denying the permission shows an explanation instead of a generic network error.

### Risks and notes
- Without the permission, an app targeting 37 cannot reach the server.
- The server address is user-configurable, so cleartext rules cannot list only one fixed host.

## TASK-60: Modernize the UI libraries (P3, optional)

**Status:** DONE. The donut is drawn on a Compose Canvas (MPAndroidChart and JitPack removed); all screens use Material 3 with its default look and the brand colours. Unit tests and lint pass; 474 of 475 screen tests passed in one full run, and the failing one (a failed media reading removal looping) passes after the fix, with the media tests around it. Not checked by eye on a phone.

### Goal
Replace dependencies that no longer move forward.

### Scope
- Material 1 to Material 3
- MPAndroidChart (old JitPack dependency): evaluate a replacement

### Acceptance criteria
- Screens keep their behavior; affected screen tests pass.

## TASK-61: Project hygiene (P3, optional)

**Status:** DONE. `.github/workflows/ci.yml` compiles, runs unit tests and lint on `main`; backup and device transfer keep only the server address. A racing view model test is fixed. Local run passes; the workflow has not run on GitHub yet (needs a push).

### Goal
Catch regressions automatically and control what gets backed up.

### Scope
- CI for compile, unit tests and lint
- `dataExtractionRules` for backup behavior

### Acceptance criteria
- CI runs on the default branch.
- Backup rules are explicit.

### Risks and notes
- CI only runs after a push; pushing is the user's decision.

## TASK-62: Cosmetic fixes seen on the phone (P3)

**Status:** DONE. The delete background of media readings is drawn only during a swipe, the add media type dialog has space between title and field, and the status bar is `colorPrimaryVariant` on every screen again. 78 affected screen tests passed before the last dialog change, 7 dialog and media tests after it.

## TASK-63: Make the chart readable (P3, later)

**Status:** DONE. Slices and legend rows are selectable, the middle of the donut names the selected category, and the chart has its own palette by position. Unit tests, lint and 26 affected screen tests pass. Not checked by eye on a phone.

### Goal
It is hard to tell which part of the donut belongs to which category.

### Scope
- tapping a slice shows its category
- tapping a legend row highlights its slice
- neighbouring slices do not use colours that blend together

### Acceptance criteria
- The user can go from a slice to its category and from a category to its slice.
- Neighbouring slices are easy to tell apart.
