# Road Rage v0.1.6 two-phone test

Use the [v0.1.6 prerelease APK](https://github.com/MCBarlan/RoadRage/releases/tag/v0.1.6) on both phones. The [tagged GitHub Actions run](https://github.com/MCBarlan/RoadRage/actions/runs/48357400403) passed.

- Test date ____________________
- Testers ____________________

| Phone detail | Phone A | Phone B |
| --- | --- | --- |
| Make and model | | |
| Android version | | |
| Fresh install or upgrade | | |
| Audio output during test | | |

Both phones need Android 8 or later and Google Play services. Start in the same room with Bluetooth and Wi-Fi enabled. Keep Road Rage in the foreground except during the backgrounding check.

## Same-room tests

Mark one result per row. Record failures in the notes below.

| Step | Expected result | Pass | Fail | Notes |
| --- | --- | :---: | :---: | --- |
| Install and open the APK on both phones. | Both phones open to **Nearby**. | ☐ | ☐ | |
| Tap **Tune in** on both phones and grant the requested permissions. Enable system Location if required on older Android versions. | Both phones show **1 listener nearby**. | ☐ | ☐ | Discovery time A / B: |
| On A, hold **Hold to talk**, say “Phone A test,” and release. | A shows recording and successful send feedback. B automatically plays the phrase clearly. | ☐ | ☐ | |
| Repeat from B to A with “Phone B test.” | B shows recording and successful send feedback. A automatically plays the phrase clearly. | ☐ | ☐ | |
| On either phone, speak while holding the button past seven seconds, then release. | Recording stops and sends at about seven seconds. The receiver hears one clip. Releasing the button produces no second clip. | ☐ | ☐ | Sender: |
| Tap **Tune out** on B. | A’s listener count drops to zero and B stops receiving. | ☐ | ☐ | |
| Tune B back in and send a short clip from A. | Both phones show one listener again and B plays the clip. | ☐ | ☐ | |
| Send B to the home screen, then reopen Road Rage. Tap **Tune in** on B and send a short clip from A. | A loses its listener while B is in the background. B requires **Tune in** after reopening, then receives and plays the clip. | ☐ | ☐ | |

## Parked-vehicle tests

Run these after the same-room checks pass. Park in separate vehicles and record the approximate distance and audio route. Leave unrun rows blank and note why.

- Approximate distance ____________________
- Phone A audio route ____________________
- Phone B audio route ____________________

| Step | Expected result | Pass | Fail | Notes |
| --- | --- | :---: | :---: | --- |
| Send a short clip from A to B. | B plays the clip clearly. Record whether playback comes through the car stereo when connected. | ☐ | ☐ | |
| Send a short clip from B to A. | A plays the clip clearly. Record whether playback comes through the car stereo when connected. | ☐ | ☐ | |

## Failure notes

Copy this block for each failure.

- Step and phone affected ____________________
- Exact status or error text ____________________
- What happened ____________________
- Reproduced on retry ____________________
