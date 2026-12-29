# Subagent brief

- JDK 17: `export JAVA_HOME='C:\Users\Mariusz\.jdks\corretto-17.0.11'`.
- No Git commands that change anything. The main session commits where AGENTS.md allows it.
- Run only the tests the change touches. Never run the full screen test set; for a small change run the single affected class or method.
- Emulator only: AVD `Medium_Phone_API_35` as `emulator-5554`. A physical phone may be attached: never touch it. No Gradle `connected*` or `install*` tasks.
- The default server address is PRODUCTION. Set `hostAddress` before the first app launch.
- Roles: the test author edits only `app/src/test` and `app/src/androidTest`; the implementation author edits only `app/src/main`; the UI verifier edits nothing.

## Screen tests (one emulator per session; stop it at the end of the session)

```bash
export JAVA_HOME='C:\Users\Mariusz\.jdks\corretto-17.0.11'
./gradlew :app:assembleDebug :app:assembleDebugAndroidTest
SDK="$LOCALAPPDATA/Android/Sdk"; A="$SDK/platform-tools/adb.exe -s emulator-5554"
# start only if `adb devices` does not list emulator-5554
("$SDK/emulator/emulator.exe" -avd Medium_Phone_API_35 -port 5554 -no-snapshot-save >/dev/null 2>&1 &)
$A wait-for-device; until [ "$($A shell getprop sys.boot_completed | tr -d '\r')" = 1 ]; do sleep 5; done
$A install -r app/build/outputs/apk/debug/app-debug.apk
$A install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
RUNNER=$($A shell pm list instrumentation | grep -i internetapi | sed -E 's/instrumentation:([^ ]+) .*/\1/' | tr -d '\r')
P=com.example.internetapi.ui
MSYS_NO_PATHCONV=1 $A shell am instrument -w -e class $P.BondScreenTest,$P.DepositScreenTest,$P.DepositScreenLoadTest,$P.DepositScreenRequestKeyTest "$RUNNER"
$A emu kill
```

Safe classes (fake API helpers, no server): the four above. `DepositScreenLoadTest` is declared in `DepositScreenTest.kt`. Other instrumentation tests may call the default server.

## Real UI: set the server before the first launch

A crash or process death can restart the app on the default (production) address. Cut the emulator off from all networks and reach the local API through adb:

```bash
$A shell cmd connectivity airplane-mode enable; $A shell svc wifi disable; $A shell svc data disable
$A reverse tcp:8080 tcp:8080
```

Then use `http://127.0.0.1:8080/api/` below, and before launching check from the device shell that `192.168.0.11:8080` is unreachable. Restore the network and remove the reverse at the end.

After install, before launching:

```bash
printf '%s\n' "<?xml version='1.0' encoding='utf-8' standalone='yes' ?>" '<map><string name="hostAddress">http://10.0.2.2:8080/api/</string></map>' \
  | $A shell "run-as com.example.internetapi sh -c 'mkdir -p shared_prefs; cat > shared_prefs/accountSharedPreferences.xml'"
$A shell run-as com.example.internetapi cat shared_prefs/accountSharedPreferences.xml
```

This overwrites other values in that preference file.
