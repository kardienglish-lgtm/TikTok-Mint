# Porting report: TikTok 47.5.3

APK: `tiktok-47-5-3_1.apk`

## Integrity
- zip: ok
- dex files: 57

## Audit (audit_compatibility.py)
```
File:      tiktok-47-5-3_1.apk
Size:      476,733,983 bytes
SHA-256:   6670ca3f93bfea379658cad3c27f05d3a380b23a0d82569cce684b7453e8ff3e
Package:   com.zhiliaoapp.musically
Version:   47.5.3 (source baseline 47.2.41)
minSdk:    23
DEX files: 57

Hook audit:
[OK] APK package                    com.zhiliaoapp.musically
[CHECK] Source baseline                APK is 47.5.3; TikTok Mint 2.0.5 source anchors target 47.2.41
[OK] Android minSdk                 23
[INFO] Application                    com.ss.android.ugc.aweme.app.host.AwemeHostApplication
[INFO] DEX layout                     57 DEX files
[MISSING] Hold-to-speed feed listener    LY/ATListenerS452S0100000_16;->onTouch$8(LY/ATListenerS452S0100000_16;Landroid/view/View;Landroid/view/MotionEvent;)Z is not defined in this APK
[MISSING] Hold-to-speed edge listener    LX/16wu;->onTouch(Landroid/view/View;Landroid/view/MotionEvent;)Z is not defined in this APK
[MISSING] Native settings-row anchor     LX/0MUp;->LIZ(LX/0MUl;ZZLX/0Lx7;I)V is not defined in this APK
[OK] HDR preference hook            Lcom/ss/android/ugc/aweme/video/simplayer/PlayerConfigImpl;->isForceHdrOff()Z is defined
[OK] Feed-heart Lottie adaptation   stable feed-like asset marker and setAnimation(String) reference found; dynamic owner matching is available
[OK] Structural hook: comment sticker tapped unique match: LX/0zRY;->LIZ
[OK] Structural hook: comment sticker sheet unique match: LX/14fh;->LJ
[CHECK] Sticker helper RQ1             old obfuscated method/signature absent; remapping remains necessary
[CHECK] Sticker helper rP              old obfuscated method/signature absent; remapping remains necessary
[CHECK] Sticker helper DD2             old obfuscated method/signature absent; remapping remains necessary
[CHECK] Sticker helper vQ1             old obfuscated method/signature absent; remapping remains necessary
[OK] Activity lifecycle class       ComponentActivity is present
[OK] Loading-view marker            setProgressBarInfo is present
[OK] Native settings group          old group class is present

Appearance-only profile candidate: YES — expected structural markers found
Static full-build readiness: NO — source adaptation is required
```

## Sticker click handlers (4-6 params, View, StickerTemplate last, returns V)
- `LX/0nmQ;` `invokeSuspend` called from `classes23.dex`
- `LX/0nmc;` `invokeSuspend` called from `classes23.dex`
- `Lcom/ss/android/ugc/aweme/im/sdk/chat/ui/adapter/ClickHandlerAssem;` `UO` called from `classes31.dex`
- `Lcom/ss/android/ugc/aweme/im/sdk/chat/ui/adapter/ClickHandlerAssem;` `aP1` called from `classes31.dex`
- `Lcom/ss/android/ugc/aweme/im/sdk/chat/ui/gif/DefaultStickerClickHandler;` `aP1` called from `classes31.dex`
- `Lcom/ss/android/ugc/aweme/im/sdk/chat/ui/gif/StoreStickerCardReusedUISlot;` `mq` called from `classes31.dex`
- `Lcom/ss/android/ugc/aweme/im/sdk/chat/ui/gif/StoreStickerCardReusedUISlot;` `mq` called from `classes31.dex`
- `Lkotlin/jvm/internal/AwS238S0300000_29_I1;` `invoke$22` called from `classes31.dex`
- `Lkotlin/jvm/internal/AwS238S0300000_29_I1;` `invoke$22` called from `classes31.dex`

## Date (Aweme.getCreateTime callers inside feed/assem)
- `Lcom/ss/android/ugc/aweme/feed/assem/videoauthorinfo/VideoAuthorInfoVM;` `paramSync2StateAccept` in `classes5.dex`

## To do before a build
- confirm the sticker and date candidates by their callers
- find the hold-to-speed listener and the native settings row by behaviour
- run `MINT_TARGET=47.5.3 ./mint build` and send build_log.txt
