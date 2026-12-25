package com.namaplay.app.downloads

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Round 101 — Jason's phone: in-app download stuck at 0%, resume
 * did nothing, Wi-Fi-only toggle on. Root causes pinned here:
 * (1) Wi-Fi detection read only the ACTIVE network, which reports
 * TRANSPORT_VPN under a VPN even over Wi-Fi, so the gate never
 * opened; (2) a manual resume re-entered the same gate (and an
 * FGS-start refusal parked it PAUSED), so the tap looked dead.
 */
class DownloadGateRound101Test {

    private fun net(
        vararg transports: DownloadGate.Transport,
        internet: Boolean = true
    ) = DownloadGate.NetworkSnapshot(transports.toSet(), internet)

    @Test
    fun `vpn over wifi still counts as wifi`() {
        // Active network is the VPN; the underlying Wi-Fi network
        // is present in the full list. Old active-only check said
        // "not Wi-Fi" forever.
        val networks = listOf(
            net(DownloadGate.Transport.VPN),
            net(DownloadGate.Transport.WIFI)
        )
        assertTrue(DownloadGate.isOnWifiOrEthernet(networks))
        assertTrue(DownloadGate.hasInternet(networks))
    }

    @Test
    fun `vpn over mobile data is not wifi`() {
        val networks = listOf(
            net(DownloadGate.Transport.VPN),
            net(DownloadGate.Transport.CELLULAR)
        )
        assertFalse(DownloadGate.isOnWifiOrEthernet(networks))
        assertTrue(DownloadGate.hasInternet(networks))
    }

    @Test
    fun `wifi without internet does not open the gate`() {
        // Captive/local-only Wi-Fi + mobile data carrying internet:
        // bytes would travel over mobile, gate stays shut.
        val networks = listOf(
            net(DownloadGate.Transport.WIFI, internet = false),
            net(DownloadGate.Transport.CELLULAR)
        )
        assertFalse(DownloadGate.isOnWifiOrEthernet(networks))
    }

    @Test
    fun `ethernet counts and empty list is offline`() {
        assertTrue(
            DownloadGate.isOnWifiOrEthernet(
                listOf(net(DownloadGate.Transport.ETHERNET))
            )
        )
        assertFalse(DownloadGate.isOnWifiOrEthernet(emptyList()))
        assertFalse(DownloadGate.hasInternet(emptyList()))
    }

    @Test
    fun `manual resume override bypasses wifi gate only`() {
        // Fresh enqueue on mobile with Wi-Fi-only: held.
        assertFalse(
            DownloadGate.mayStart(
                wifiOnly = true, onWifiOrEthernet = false,
                hasNetwork = true, waitingForNetwork = false,
                autoResume = true
            )
        )
        // Explicit resume of that item: starts now.
        assertTrue(
            DownloadGate.mayStart(
                wifiOnly = true, onWifiOrEthernet = false,
                hasNetwork = true, waitingForNetwork = false,
                autoResume = true, wifiGateOverride = true
            )
        )
        // Override never invents a network.
        assertFalse(
            DownloadGate.mayStart(
                wifiOnly = true, onWifiOrEthernet = false,
                hasNetwork = false, waitingForNetwork = true,
                autoResume = true, wifiGateOverride = true
            )
        )
        // Overridden active download does not yield to the gate.
        assertFalse(
            DownloadGate.mustYieldToWifiGate(
                wifiOnly = true, onWifiOrEthernet = false,
                wifiGateOverride = true
            )
        )
        assertTrue(
            DownloadGate.mustYieldToWifiGate(
                wifiOnly = true, onWifiOrEthernet = false
            )
        )
    }

    @Test
    fun `waiting for wifi is queued gated and not overridden`() {
        assertTrue(
            DownloadGate.isWaitingForWifi(
                DownloadStatus.QUEUED, wifiOnly = true,
                onWifiOrEthernet = false
            )
        )
        assertFalse(
            DownloadGate.isWaitingForWifi(
                DownloadStatus.QUEUED, wifiOnly = true,
                onWifiOrEthernet = true
            )
        )
        assertFalse(
            DownloadGate.isWaitingForWifi(
                DownloadStatus.QUEUED, wifiOnly = false,
                onWifiOrEthernet = false
            )
        )
        assertFalse(
            DownloadGate.isWaitingForWifi(
                DownloadStatus.QUEUED, wifiOnly = true,
                onWifiOrEthernet = false, wifiGateOverride = true
            )
        )
        assertFalse(
            DownloadGate.isWaitingForWifi(
                DownloadStatus.PAUSED, wifiOnly = true,
                onWifiOrEthernet = false
            )
        )
    }

    @Test
    fun `queued gated download can be resumed`() {
        assertTrue(DownloadLogic.canResume(DownloadStatus.QUEUED))
        assertTrue(DownloadLogic.canResume(DownloadStatus.PAUSED))
        assertFalse(DownloadLogic.canResume(DownloadStatus.DOWNLOADING))
        assertFalse(DownloadLogic.canResume(DownloadStatus.COMPLETED))
    }

    @Test
    fun `wifi gate override survives persistence round trip`() {
        val record = DownloadRecord(
            id = "r101", title = "Film",
            url = "https://cdn.example.com/f.mp4",
            fileName = "Film.mp4", mimeType = "video/mp4",
            status = DownloadStatus.QUEUED,
            wifiGateOverride = true
        )
        val restored = DownloadStore.deserialize(
            DownloadStore.serialize(listOf(record))
        ).single()
        assertEquals(record, restored)
        assertTrue(restored.wifiGateOverride)
    }

    @Test
    fun `legacy record without override decodes as gated`() {
        val json = """{"version":1,"items":[
            {"id":"old","title":"T","url":"https://x.com/f.mp4",
             "fileName":"T.mp4","status":"QUEUED"}
        ]}"""
        val restored = DownloadStore.deserialize(json).single()
        assertFalse(restored.wifiGateOverride)
    }
}
