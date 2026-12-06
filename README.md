# Lock Timer

Locks the phone after a set number of minutes. Unlock with your normal phone PIN.

## Build and install
1. Unzip, then in Android Studio choose File > Open and select the LockTimer folder. Let Gradle sync.
2. On the phone: Settings > About phone > Software information > tap "Build number" 7 times (turns on Developer options),
   then Settings > Developer options > USB debugging ON.
3. If install is blocked: Settings > Security and privacy > Auto Blocker > turn OFF (you can turn it back on afterwards).
4. Plug the phone in with USB, pick it in the device list in Android Studio and press Run (green triangle).

## First use
- Tap "Step 1: Allow this app to lock the screen" and Activate.
- Allow notifications (for the 1-minute warning).

## Every day
- Open Lock Timer, pick minutes, tap Start. The app goes to the home screen.
- 1 minute before the end a "1 minute left" notification appears.
- At the end the phone locks. Only your PIN unlocks it.
- To stop early: open the app, tap "Stop timer" and confirm with your PIN.

## Notes
- Restarting the phone cancels a running timer.
- To uninstall: Settings > Security and privacy > More security settings > Device admin apps > turn off Lock Timer, then uninstall.
