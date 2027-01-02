# Call flow script

`call_flows.py` runs Koler's main call flows on an emulator and prints PASS or FAIL for each.
It exits non-zero if any flow fails.

| Flow | Checks |
|---|---|
| `incoming_screen_off` | Screen off, a call rings: the call screen opens. |
| `incoming_in_use` | Phone unlocked, a call rings: the notification is on the `call_incoming` channel and the call screen stays closed. |
| `incoming_vibrate` | Vibrate mode on, a call rings: Android vibrates for the ringtone. |
| `update_while_ringing` | The caller's number changes while ringing: the notification shows the new number. |
| `answer` | Tapping Accept on the call screen makes the call active. |
| `second_call` | A second call rings during an active call: the call screen shows Accept, and accepting holds the first call. |
| `outgoing` | Dialing opens the call screen, the call connects, and Hangup ends it. |
| `end_remote` | An answered call is hung up by the other side. |
| `reject` | Tapping Hangup on the ringing call screen rejects the call. |
| `missed` | The other side hangs up while the call rings. |
| `upgrade` | Installing over the previous release gives the same notification channels as a fresh install. Runs only with `--old-apk`. |

Every way a call ends (`outgoing`, `end_remote`, `reject`, `missed`) also checks that the call
notification is removed and the call screen is closed.

Incoming calls come from a fake call service that exists only in debug builds
(`koler/src/debug`). It goes through Android's real call system, so Koler handles these calls
exactly like SIM calls. The emulator's own modem can ring only one call at a time, so it is used
for the outgoing flow only.

## Run

Needs an emulator on API 29 or newer, in English (buttons are found by their labels), with no
screen lock, and Python 3.12 or newer.

```bash
./gradlew :koler:assembleDebug
python3 scripts/call_flows.py --serial emulator-5554
```

The script installs the debug build, makes Koler the default phone app and turns on the fake
call account. Run single flows by name, for example `python3 scripts/call_flows.py --serial
emulator-5554 second_call`. Add `--no-install` to test the build already on the emulator.

## Upgrade check

A shipped release is signed with the release key, so a debug build cannot install over it. Build
the previous release from its tag with the debug key instead:

```bash
git worktree add /tmp/koler-previous v1.7.0
cd /tmp/koler-previous && ./gradlew :koler:assembleDebug
python3 scripts/call_flows.py --serial emulator-5554 --old-apk /tmp/koler-previous/koler/build/outputs/apk/debug/koler-debug.apk upgrade
```

The `upgrade` flow uninstalls Koler, so it wipes Koler's data on the emulator. It reinstalls the
new build and the fake call account at the end, even when it fails.

Android keeps an existing channel's importance and sound on upgrade. A channel changed in the new
build is therefore only wrong on upgraded phones, which is what this flow catches.

## Fake calls by hand

```bash
adb shell am broadcast --include-stopped-packages -n com.chooloo.www.koler/.testcall.TestCallReceiver -a com.chooloo.www.koler.test.INCOMING --es number 5550001
adb shell am broadcast --include-stopped-packages -n com.chooloo.www.koler/.testcall.TestCallReceiver -a com.chooloo.www.koler.test.UPDATE --es number 5550002
adb shell am broadcast --include-stopped-packages -n com.chooloo.www.koler/.testcall.TestCallReceiver -a com.chooloo.www.koler.test.HANGUP
adb shell am broadcast --include-stopped-packages -n com.chooloo.www.koler/.testcall.TestCallReceiver -a com.chooloo.www.koler.test.FAIL --es reason LOST_SIGNAL --es description Dropped
```

`HANGUP` ends every fake call as if the other side hung up. Run the script once first so the
fake call account is turned on.
