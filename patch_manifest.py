#!/usr/bin/env python3
"""Patch AndroidManifest.xml hasil apktool: splash sebagai launcher + layar Prisma Tweaks."""
import re, sys
p = sys.argv[1]
s = open(p, encoding="utf-8").read()

if "SplashActivity" not in s:
    m = re.search(r'<activity\b[^>]*android:name="moe\.shizuku\.manager\.MainActivity"[^>]*?(/>|>.*?</activity>)', s, re.S)
    if not m: sys.exit("MainActivity tidak ditemukan")
    block = m.group(0)
    il = re.search(r'\s*<intent-filter>(?:(?!</intent-filter>).)*?android\.intent\.action\.MAIN(?:(?!</intent-filter>).)*?android\.intent\.category\.LAUNCHER.*?</intent-filter>', block, re.S)
    if not il: sys.exit("intent-filter LAUNCHER tidak ditemukan")
    s = s.replace(block, block.replace(il.group(0), ""))
    splash = '''
        <activity android:name="com.prismadroid.shizuku.splash.SplashActivity"
            android:exported="true"
            android:theme="@android:style/Theme.DeviceDefault.NoActionBar"
            android:configChanges="orientation|screenSize|keyboardHidden|smallestScreenSize|screenLayout">
            <intent-filter>
                <action android:name="android.intent.action.MAIN"/>
                <category android:name="android.intent.category.LAUNCHER"/>
            </intent-filter>
        </activity>
'''
    s = s.replace("</application>", splash + "    </application>", 1)

if "TweaksActivity" not in s:
    tweaks = '''
        <activity android:name="com.prismadroid.shizuku.splash.TweaksActivity"
            android:label="Prisma Tweaks"
            android:exported="true"
            android:theme="@android:style/Theme.DeviceDefault.NoActionBar">
            <intent-filter>
                <action android:name="android.intent.action.MAIN"/>
                <category android:name="android.intent.category.LAUNCHER"/>
            </intent-filter>
        </activity>
'''
    s = s.replace("</application>", tweaks + "    </application>", 1)

if "WRITE_SECURE_SETTINGS" not in s:
    s = s.replace("<application", '<uses-permission android:name="android.permission.WRITE_SECURE_SETTINGS"/>\n    <application', 1)

open(p, "w", encoding="utf-8").write(s)
print("manifest dipatch")
