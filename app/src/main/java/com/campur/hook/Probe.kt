package com.campur.hook

import android.media.AudioManager
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import de.robv.android.xposed.IXposedHookLoadPackage
import de.robv.android.xposed.XC_MethodHook
import de.robv.android.xposed.XposedBridge
import de.robv.android.xposed.XposedHelpers
import de.robv.android.xposed.callbacks.XC_LoadPackage
import java.util.concurrent.atomic.AtomicInteger

class Probe : IXposedHookLoadPackage {
    private val readCount = AtomicInteger(0)
    private val trackCount = AtomicInteger(0)
    private val keys = listOf("audio", "sound", "opensl", "aaudio", "rtc", "voice", "mic",
        "engine", "webrtc", "agora", "effect", "media", "oboe", "record", "capture", "live", "ve")

    private fun log(s: String) = XposedBridge.log("CAMPUR: $s")

    private fun safe(name: String, f: () -> Unit) {
        try { f() } catch (e: Throwable) { log("gagal hook $name: ${e.message}") }
    }

    override fun handleLoadPackage(lp: XC_LoadPackage.LoadPackageParam) {
        if (lp.packageName != "com.ss.android.ugc.trill" &&
            lp.packageName != "com.zhiliaoapp.musically") return
        val proc = lp.processName
        log("v2 dimuat di ${lp.packageName} proses $proc")

        safe("AudioRecord ctor") {
            XposedBridge.hookAllConstructors(AudioRecord::class.java, object : XC_MethodHook() {
                override fun afterHookedMethod(p: MethodHookParam) {
                    val r = p.thisObject as AudioRecord
                    log("AudioRecord DIBUAT: ${r.sampleRate}Hz, ${r.channelCount}ch, sumber=${r.audioSource}, proses $proc")
                }
            })
        }
        safe("AudioRecord start") {
            XposedBridge.hookAllMethods(AudioRecord::class.java, "startRecording", object : XC_MethodHook() {
                override fun beforeHookedMethod(p: MethodHookParam) { log("AudioRecord startRecording, proses $proc") }
            })
        }
        safe("AudioRecord read") {
            XposedBridge.hookAllMethods(AudioRecord::class.java, "read", object : XC_MethodHook() {
                override fun afterHookedMethod(p: MethodHookParam) {
                    val n = readCount.incrementAndGet()
                    if (n == 1 || n % 1000 == 0) log("AudioRecord read #$n hasil=${p.result}")
                }
            })
        }
        safe("MediaRecorder") {
            XposedBridge.hookAllMethods(MediaRecorder::class.java, "setAudioSource", object : XC_MethodHook() {
                override fun beforeHookedMethod(p: MethodHookParam) { log("MediaRecorder setAudioSource ${p.args.joinToString()}") }
            })
            XposedBridge.hookAllMethods(MediaRecorder::class.java, "start", object : XC_MethodHook() {
                override fun beforeHookedMethod(p: MethodHookParam) { log("MediaRecorder start") }
            })
        }
        safe("AudioManager") {
            for (m in listOf("setMode", "setSpeakerphoneOn", "setMicrophoneMute", "setCommunicationDevice", "setBluetoothScoOn", "startBluetoothSco")) {
                XposedBridge.hookAllMethods(AudioManager::class.java, m, object : XC_MethodHook() {
                    override fun beforeHookedMethod(p: MethodHookParam) { log("AudioManager.$m(${p.args.joinToString()})") }
                })
            }
        }
        safe("AudioTrack play") {
            XposedBridge.hookAllMethods(AudioTrack::class.java, "play", object : XC_MethodHook() {
                override fun beforeHookedMethod(p: MethodHookParam) {
                    if (trackCount.incrementAndGet() <= 6) {
                        val t = p.thisObject as AudioTrack
                        log("AudioTrack play: ${t.sampleRate}Hz, ${t.channelCount}ch, proses $proc")
                    }
                }
            })
        }
        safe("loadLibrary") {
            XposedHelpers.findAndHookMethod(System::class.java, "loadLibrary", String::class.java, object : XC_MethodHook() {
                override fun beforeHookedMethod(p: MethodHookParam) { libLog(p.args[0] as? String, proc) }
            })
            XposedHelpers.findAndHookMethod(System::class.java, "load", String::class.java, object : XC_MethodHook() {
                override fun beforeHookedMethod(p: MethodHookParam) { libLog(p.args[0] as? String, proc) }
            })
        }
        log("hook v2 terpasang")
    }

    private fun libLog(name: String?, proc: String) {
        val n = name ?: return
        val l = n.lowercase()
        if (keys.any { l.contains(it) }) log("LIB dimuat: $n (proses $proc)")
    }
}
