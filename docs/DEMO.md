# Using EchoPilot

## First run

Use the signed debug APK on an ARM64 phone or x86-64 emulator running Android 12 or newer. Allow room for the app and about 150 MB of extracted model files. This version uses dev.echopilot.next so it can coexist with the earlier debug build. It starts with its own empty preferences. Rebuilding with a different debug key may require a separate test device or uninstalling the matching package, which clears its preferences.

The board, keyboard, screen reader sample and bundled speech packs need no network setup. Tap **Android offline** to choose a TinyASR pack. Tap the microphone, allow recording if desired, speak and tap again to finish. Recording ends after nine seconds. Model extraction can delay the first response. Tap **Audio off** for spoken English replies if the device has a local English voice. If audio fails, type into the same command field and tap **Run**.

## 90-second demo

1. In airplane mode, open **Screen AI**. Ask “Where will the robotics workshop take place?” Check the quoted answer against Pune in the sample bulletin.
2. Try “cheapest above four stars”. The ₹250 visitor ticket fails the rating condition. The ₹350 student ticket wins over the ₹550 weekend pass.
3. Say “save as deals”. Choose **Paste text** and paste the lines below. Say “run deals”. It should choose Blue at ₹410. Change Blue to ₹510 and run again. Green now wins. Say “forget deals” when done.

```text
Green ₹450 • 4.3 stars
Blue ₹410 • 4.6 stars
Red ₹200 • 3.9 stars
```

4. Select **मराठी** and try “सर्वात स्वस्त” for the cheapest row regardless of rating. Switch back to English for full questions.
5. Back on **Trip board**, say “create routine morning to battery status then cheapest before 10 am then open that one”. Say “run morning” and close the details. Tap **Change fares** and run again. The result moves from Sahyadri Line at ₹440 to Western Express at ₹380. Say “forget morning” to remove it.

The Pune–Mumbai fares are sample data. No ticket is booked. The three routine types have separate storage. My bus saves one trip search. Screen AI saves named comparisons or summaries. A multi-step routine on the home screen accepts two to five supported steps, runs on request, and stops on a failed search.

## Language examples

| Select manually | Try on Trip board | Meaning |
| --- | --- | --- |
| English | open settings | Open Android Settings |
| हिन्दी | सेटिंग्स खोलो | Open Android Settings |
| मराठी | सर्वात स्वस्त | Find the cheapest |
| اردو | سب سے سستا | Find the cheapest |
| Русский | открой камеру | Open Camera |
| Українська | відкрий налаштування | Open Settings |

Command aliases are in core/Language.kt. A few Romanized phrases such as “settings kholo” and “isko open karo” also work. The recognizer does not auto-detect languages. Speech support covers a limited command vocabulary. Dialogs, routine syntax, question answering and spoken replies are English. The bundled OCR model reads Latin script. Paste text instead if OCR misses rows or a price symbol. A quote from the model can be incorrect. Check the visible source before acting.

## Controls

| Command or button | Behavior |
| --- | --- |
| Phone controls → Choose an app | Pick a launcher or say “open” followed by its exact installed name. |
| Study mode | Limits app launches from EchoPilot and stops its active Pilot session. Other Android launchers remain available. |
| Commute mode | Rechecks My bus, defaulting to cheapest before 10 am. Say “normal mode” to exit either scene. |
| Wave down / Wave up | Say the direction, then briefly cover and uncover the proximity sensor within eight seconds to scroll once. On phones without a usable sensor, use “scroll down” or “scroll up”. |
| Battery status | Shows available battery percentage, battery temperature, Java heap use and Android power or thermal advice. “Battery saver” opens the system setting when available. No vendor-specific performance switches are changed. |
| Create routine focus to study mode then open calculator | Saves the sequence. Say “run focus” or “forget focus”. Supported steps include battery status, summary, study or commute mode, trip search and a final calculator, Screen AI or selected trip launch. |
| Screen AI → Pick screenshot | Choose an image explicitly. Check recognized text below the answer. Use one INR, Rs or ₹ price per line. Try “highest rated”, “second cheapest”, “cheapest before 10 am” or “summary”. The last time on a row is treated as arrival. |

## Optional live Pilot

Android accessibility access is broad. Leave it disabled for the board, model, screenshot reader, clipboard paste and app launcher. For a live test, choose a non-sensitive app with ordinary text labels. Avoid private screens. Filtering is heuristic.

1. In **Phone controls**, read the disclosure and use **Accessibility settings**. Enable **EchoPilot 2 navigation** only if you want the service. If the OS restricts the service, use a pasted example or selected screenshot.
2. Return to **Choose an app**, select the target and choose **Use Pilot**. The session lasts five minutes. Tap the floating **Pilot** button when the target screen is ready. A read occurs on request.
3. Ask a question, choose **Summary**, try “tap Library”, or select a row and say “open that one”. For text entry first focus an empty non-private field in the target app, then tap Pilot and say “type hello”. Inspect the preview and confirm the requested operation. The app does not press Send. The target app can respond to edits immediately.
4. A separate **Settings** panel recognizes “what can I open”, “tap display”, “tap battery”, “scroll down” and “go back”. Device languages, changing layouts, multiple scroll areas or hidden labels can prevent an action. The remote checks for a matching target when it returns to the original screen.
5. Use **Stop remote** or **Stop active remote** to end the session. Disable the service in Android accessibility settings to revoke access. No scheduled actions, background microphone, cloud fallback or automatic messaging are provided.

