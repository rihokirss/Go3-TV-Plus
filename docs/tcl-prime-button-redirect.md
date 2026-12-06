# TCL Prime Video, Sony and Chromecast Netflix button redirect

This note describes the device-specific workarounds that make the TCL Prime
Video and Sony Netflix remote buttons launch Go3 Air. The helper is
intentionally separate from the TV app: branded global keys are intercepted by
Android before a normal activity can receive them.

## What the remote sends

On the tested TCL Google TV and its `BT_RC833A_B5 Consumer Control` input
device, pressing Prime Video produced:

```text
MSC_SCAN 000c005f
EV_KEY   02f0 DOWN
EV_KEY   02f0 UP
```

TCL/Google TV then turns this into a protected global launch request for:

```text
com.amazon.amazonvideo.livingroom/com.amazon.ignition.IgnitionActivity
```

If Prime Video is not enabled for the current user, TCL's partner customizer
opens the Prime Video installation page instead.

## Why an ordinary redirect APK does not work

- The global key is consumed before `Activity.onKeyDown` and an Android
  accessibility service can receive it.
- `com.google.global_button.ACTION_LAUNCH_APP` is protected with Google's
  signature/privileged permission, so a regular broadcast receiver cannot
  intercept it.
- An APK cannot safely use `com.amazon.amazonvideo.livingroom` as its package:
  the system image already knows that package and only accepts an update signed
  with Amazon's matching certificate.
- The TCL resource overlay that assigns global keys is immutable on a normal,
  non-rooted device.
- The Google TV launcher's exported
  `com.google.android.apps.tv.launcherx.CONFIGURE_GLOBAL_BUTTON` action is left
  in its manifest, but the tested launcher version ignores that action in its
  receiver implementation.

No signature checks, Android permissions, or system partitions are bypassed by
this workaround.

## Autonomous helper app

The optional `tclredirect` module builds a separate, device-aware helper APK. On TCL it connects to
the TV's ADB daemon through `127.0.0.1:5555`, using its own RSA key stored in
the helper's device-protected private storage. It then starts a small process
with Android's ADB shell identity. The process:

1. finds the Bluetooth remote's Consumer Control input device;
2. watches for raw key code `02f0` going down;
3. starts `ee.local.go3tvplus.debug/ee.local.go3tvplus.MainActivity`;
4. disables `com.tcl.partnercustomizer` for user 0 so the Prime installation
   page cannot win the launch race.

The helper also:

- grants its own package TCL's `APP_AUTO_START` app-op through the authorized
  local ADB connection;
- receives `BOOT_COMPLETED` and schedules an immediate listener check;
- runs a persisted 15-minute JobScheduler check, so Android killing the shell
  process does not leave the button permanently broken;
- requires no computer or home server after the one-time setup.

Build and install the helper:

```bash
./gradlew :tclredirect:assembleRelease
adb -s <TCL_IP>:5555 install -r \
  tclredirect/build/outputs/apk/release/tclredirect-release.apk
```

### Yamaha R-N301 with Sony BRAVIA

The BRAVIA ATV3 4K helper can control a Yamaha R-N301 on the same local network.
Build it for the intended TV by naming the TV as shown in Android's device
settings. Ordinary builds omit the Yamaha setup. The helper also checks this
name and model before starting Yamaha control.

```bash
./gradlew :tclredirect:assembleRelease -Pgo3YamahaTvName="TV device name"
```

In **Go3 Air nupusuunaja**, open **Yamaha juhtimine väljas**, select **Leia Yamaha**
and choose the receiver. You can also enter its local IPv4 address. The helper
saves the receiver's serial number and uses SSDP on the local subnet to find
that receiver again and update its address after a DHCP change. An existing IP
setup is paired automatically if the receiver responds at the saved address.
Enable **Net Standby** on
the receiver and **Go3 Air Netflixi nupusuunaja** in Android's accessibility
settings. Keep the optical audio cable connected. The TV sends commands directly
to the receiver. Select **Audio system** under the TV's speaker settings to
hear the Yamaha alone. In this mode the helper reads the Sony volume and mute
state because the TV stops sending audio change notifications.

The helper selects **Optical** when the TV turns on. The Sony remote changes
the current Yamaha level by the same number of steps and controls mute while
Optical is selected. On TV standby the helper restores the prior input
and leaves the receiver on if that source was running when the TV turned on.
If the receiver was in standby, the helper restores the input and then puts it
back in standby. A source chosen manually during viewing takes precedence.
Restoring **NET RADIO** selects that input. Yamaha opens its station menu.

### TCL setup

Open **Go3 Air nupusuunaja**, choose **Seo ADB ja käivita**, and approve the
Android ADB dialog with **Always allow** selected. This is the helper's own key,
not the computer's key. Network ADB must remain enabled on the TCL.

The remote listener and its log live at:

```text
/data/local/tmp/go3-button-redirect.sh
/data/local/tmp/go3-button-redirect.pid
/data/local/tmp/go3-button-redirect.log
```

Useful checks:

```bash
adb -s <TCL_IP>:5555 shell \
  'cat /data/local/tmp/go3-button-redirect.pid'
adb -s <TCL_IP>:5555 shell \
  'tail /data/local/tmp/go3-button-redirect.log'
```

On the physical restart test, the old listener PID was `4749`; the helper
created a new listener with PID `4262` about nine seconds after Android reported
boot completion.

## Sony Netflix button

The tested Sony BRAVIA remote maps scan code `583` (`0x0247`) to Android
`KEYCODE_BUTTON_4` (`191`). Sony maps that global key directly to
`com.netflix.ninja/.MainActivity`, so a normal manifest broadcast receiver does
not receive it. Disabling Netflix alone only makes Sony display “feature not
available”.

On Sony, the same helper enables its own accessibility key-filter service using
the one-time authorized local ADB connection. The service consumes
`KEYCODE_BUTTON_4` before Sony's global-key handler and launches Go3 Air.
Enabling it preserves any accessibility services that were already active.
The enabled-service setting is persistent, so no shell listener, computer,
network ADB connection, or periodic recovery job is required after setup.

The helper disables `com.netflix.ninja` for user 0 during setup. Choosing the
helper's **Taasta Netflixi nupp** action removes only the Go3 key-filter service
from the enabled accessibility-service list and re-enables Netflix. The tested
physical press was recorded as:

```text
I/Go3ButtonRedirect: Netflix button intercepted; opening Go3 Air
mResumedActivity: ee.local.go3tvplus.debug/ee.local.go3tvplus.MainActivity
```

## Chromecast Netflix button (physical press verified)

On Chromecast HD (`boreal`, tested at `.138`), the original Chromecast Remote
(`18d1:9450`) sends HID usage `000c0078` and Linux `KEY_UNKNOWN` (scan code 240)
for Netflix. The helper's 1.2.0-preview accessibility filter matches that scan
code only on the original remote, on `boreal` or `sabrina`. Other buttons and
other input devices are passed through. Support on `sabrina` is not yet tested.

The preview is installed on `.138`. On 2026-09-05 a physical Netflix press
produced `Netflix button intercepted; opening Go3 Air`, and Android's resumed
activity was `ee.local.go3tvplus.debug/ee.local.go3tvplus.MainActivity`. The user
also confirmed that it worked. Netflix has NOT been disabled or removed.

Unlike TCL's helper, this mode uses Android's persistent accessibility-service
setting, with no local ADB listener or recovery job. Setup and restore open
Android Accessibility settings: enable or disable **Go3 Air Netflixi
nupusuunaja** there. A restart test is still pending. Before setup `.138` had
no enabled accessibility services (`null`, `accessibility_enabled=0`). Setup
preserved any existing entries while adding only the helper service.

## Restoring TCL's original behaviour

Open the helper and choose **Taasta Prime-nupp**. This stops the listener,
re-enables TCL's partner customizer, changes `APP_AUTO_START` back to `ignore`,
cancels the helper jobs, and clears its configured state.

The tested TV still has Prime Video in its read-only system image, even when it
has been removed for user 0. It can be restored without downloading an APK:

```bash
adb -s <TCL_IP>:5555 shell \
  cmd package install-existing --user 0 com.amazon.amazonvideo.livingroom
```

## Known constraints

### TCL reconnect failure and 1.2.1-preview fix (2026-09-05)

TCL still had helper 1.0.0. Its live `getevent -lt /dev/input/event4`
process held `/dev/input/event4 (deleted)` open, while a new remote device
already existed at the same path. Its last recorded Prime press was September
1. The periodic check only saw a live parent PID and therefore did not recover
the stale listener. This was independent of updating the main Go3 Air APK.

Installed helper 1.2.1-preview in place, preserving its authorized ADB key.
The package-replacement job automatically migrated the legacy listener to
`go3-button-redirect.sh`. The listener uses `getevent -lt` without a fixed
device path, allowing getevent's inotify handling to follow device removal and
addition. Bootstrap also checks the script revision and a live getevent child;
an absent success marker is now a setup error instead of being silently accepted.
The old listener was stopped; only its historical log was retained.

Verified installation and automatic listener startup on TCL. Physical Prime
press and remote disconnect/reconnect tests are still pending.

- This is specific to the tested TCL remote and raw key code `02f0`.
- Disabling network ADB prevents the helper from recreating the listener.
- Clearing helper app data deletes its RSA key and requires one-time ADB
  authorization again.
- Uninstalling the helper does not execute its restore button. Restore the
  original button before uninstalling, or re-enable the partner customizer with
  ADB.
