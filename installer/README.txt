DOG ON LOOP TV
==============

A home screen for Android TVs with Android 6 or newer.
You need a Windows computer and the TV on the same home network. About 10 minutes.


INSTALL

1. Right-click the zip file, choose "Extract All", and open the new folder.
2. Double click "Install on a TV.bat".
   If Windows warns you, choose "More info" and then "Run anyway".
3. On the TV, three things (the window repeats them):
   - Settings, Device preferences (or System), About: press OK seven times on "Build".
   - Go back one step, open Developer options, turn on "Network debugging",
     "ADB debugging", "USB debugging" or "Wireless debugging", whichever is there.
   - When the TV asks "Allow debugging?", tick "Always allow" and choose OK.
4. Pick your TV from the list. The rest goes by itself.
5. At the end it asks if this should be your home screen. Type Y or N.
6. Turn debugging off again on the TV. That is safer.

The first time, it downloads a small tool from Google (dl.google.com, about 8 MB).
If Windows asks whether "adb" may use the network, allow it for private networks.


UNDO

Turn debugging on again on the TV, then double click "Undo.bat".
It turns the old home screen on, then removes this one and its settings.


GOOD TO KNOW

- You can run "Install on a TV.bat" again at any time. Your settings stay.
- The old home screen is only turned off, never deleted, and only after the new one
  has opened and stayed open. If something goes wrong, it is turned on again.
- After a big TV update the old home screen can come back. Run the install again.
- If the computer or the Wi-Fi drops out while it works, the TV turns its old home
  screen on by itself: after 3 minutes, or 45 when you were updating. Leave the TV
  and debugging on until then, or run the install again.
- Works with several TVs: run it once for each.


IF SOMETHING DOESN'T WORK

- TV not found: check that both are on the same network (not the guest Wi-Fi).
  Then choose A and type the address from Settings, Network, your Wi-Fi.
- The TV shows a pairing code: choose P and type what the TV shows.
- The TV never asks "Allow debugging?": turn debugging off and on, then start again.
- Not enough space: remove an app you don't use.
- Details of the last run: paste this into the address bar of a folder window:
  %LOCALAPPDATA%\Dog on Loop TV\log.txt
