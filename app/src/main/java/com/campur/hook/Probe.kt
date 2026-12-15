package com.campur.hook

import android.media.AudioRecord
import de.robv.android.xposed.IXposedHookLoadPackage
import de.robv.android.xposed.XC_MethodHook
import de.robv.android.xposed.XposedBridge
import de.robv.android.xposed.callbacks.XC_LoadPackage
import java.util.concurrent.atomic.AtomicInteger

class Probe : IXposedHookLoadPackage {
    private val readCount = AtomicInteger(0)

    private fun log(s: String) = XposedBridge.log("CAMPUR: $s")

    override fun handleLoadPackage(lp: XC_LoadPackage.LoadPackageParam) {
        if (lp.packageName != "com.ss.android.ugc.trill" &&
            lp.packageName != "com.zhiliaoapp.musically") return
        log("dimuat di ${lp.packageName} proses ${lp.processName}")
        try {
            XposedBridge.hookAllConstructors(AudioRecord::class.java, object : XC_MethodHook() {
                override fun afterHookedMethod(p: MethodHookParam) {
                    val r = p.thisObject as AudioRecord
                    log("AudioRecord DIBUAT: ${r.sampleRate}Hz, ${r.channelCount}ch, sumber=${r.audioSource}, proses ${lp.processName}")
                }
            })
            XposedBridge.hookAllMethods(AudioRecord::class.java, "startRecording", object : XC_MethodHook() {
                override fun beforeHookedMethod(p: MethodHookParam) { log("startRecording dipanggil") }
            })
            XposedBridge.hookAllMethods(AudioRecord::class.java, "read", object : XC_MethodHook() {
                override fun afterHookedMethod(p: MethodHookParam) {
                    val n = readCount.incrementAndGet()
                    if (n == 1 || n % 1000 == 0) {
                        val t = p.args.joinToString(",") { it?.javaClass?.simpleName ?: "null" }
                        log("read #$n args=($t) hasil=${p.result}")
                    }
                }
            })
            log("hook terpasang")
        } catch (e: Throwable) {
            log("gagal hook: ${e.message}")
        }
    }
}
