package com.metrolist.shared.deviceconnect

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DeviceNetworkInterfaceTest {
    @Test
    fun vpnAdaptersAreNotTheHomeNetwork() {
        assertFalse(isDeviceConnectLanInterfaceName("iftype53_32768", "Mullvad Tunnel"))
        assertFalse(isDeviceConnectLanInterfaceName("ethernet_32771", "TAP-Windows Adapter V9"))
        assertFalse(isDeviceConnectLanInterfaceName("ethernet_32772", "WireGuard Tunnel"))
        assertFalse(isDeviceConnectLanInterfaceName("tun0"))
    }

    @Test
    fun ordinaryAdaptersAreTheHomeNetwork() {
        assertTrue(isDeviceConnectLanInterfaceName("ethernet_32770", "Realtek PCIe GbE Family Controller"))
        assertTrue(isDeviceConnectLanInterfaceName("wireless_32768", "Intel(R) Wi-Fi 6 AX200 160MHz"))
        assertTrue(isDeviceConnectLanInterfaceName("wlan0"))
        assertTrue(isDeviceConnectLanInterfaceName("en0"))
    }
}
