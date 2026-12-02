#!/usr/bin/env python3
"""Pindahkan MAIN/LAUNCHER dari MainActivity ke SplashActivity di AndroidManifest.xml hasil apktool."""
import re, sys
p = sys.argv[1]
s = open(p, encoding="utf-8").read()
if "SplashActivity" in s:
    sys.exit("sudah dipatch")

m = re.search(r'<activity\b[^>]*android:name="moe\.shizuku\.manager\.MainActivity"[^>]*?(/>|>.*?</activity>)', s, re.S)
if not m: sys.exit("MainActivity tidak ditemukan")
block = m.group(0)
il = re.search(r'\s*<intent-filter>(?:(?!</intent-filter>).)*?android\.intent\.action\.MAIN(?:(?!</intent-filter>).)*?android\.intent\.category\.LAUNCHER.*?</intent-filter>', block, re.S)
if not il: sys.exit("intent-filter LAUNCHER tidak ditemukan")
new_block = block.replace(il.group(0), "")
s = s.replace(block, new_block)

splash = '''
        <activity android:name="com.prismadroid.shizuku.splash.SplashActivity"
            android:exported="true"
            android:theme="@android:style/Theme.DeviceDefault.NoActionBar"
            android:configChanges="orientation|screenSize|keyboardHidden|smallestScreenSize|screenLayout"
            android:excludeFromRecents="false">
            <intent-filter>
                <action android:name="android.intent.action.MAIN"/>
                <category android:name="android.intent.category.LAUNCHER"/>
            </intent-filter>
        </activity>
'''
s = s.replace("</application>", splash + "    </application>", 1)
open(p, "w", encoding="utf-8").write(s)
print("manifest dipatch")
