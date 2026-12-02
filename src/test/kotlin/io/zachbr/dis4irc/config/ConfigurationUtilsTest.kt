/*
 * This file is part of Dis4IRC.
 *
 * Copyright (c) Dis4IRC contributors
 *
 * MIT License
 */

package io.zachbr.dis4irc.config

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.spongepowered.configurate.CommentedConfigurationNode

class ConfigurationUtilsTest {
    private fun bridgeNode(): CommentedConfigurationNode {
        val bridge = CommentedConfigurationNode.root().node("bridges", "default")
        bridge.makeDefaultNode()
        bridge.node("discord-api-key").set("test-token")
        return bridge
    }

    @Test
    fun testDefaultIgnoredNicksAreUnderIrc() {
        val bridge = bridgeNode()

        assertTrue(bridge.node("join-quit-ignore-nicks").virtual())
        assertFalse(bridge.node("irc", "join-quit-ignore-nicks").virtual())
        assertEquals(emptySet<String>(), bridge.toBridgeConfiguration().irc.joinQuitIgnoreNicks)
    }

    @Test
    fun testIgnoredNicksAreNormalizedAndScopedToIrc() {
        val bridge = bridgeNode()
        bridge.node("join-quit-ignore-nicks").setList(String::class.java, listOf("WrongScope"))
        bridge.node("irc", "join-quit-ignore-nicks")
            .setList(String::class.java, listOf(" SomeBot ", "SOMEBOT", "", "  ", "Regular"))

        assertEquals(setOf("somebot", "regular"), bridge.toBridgeConfiguration().irc.joinQuitIgnoreNicks)
    }

    @Test
    fun testExistingConfigGetsEmptyIrcDefault() {
        val bridge = bridgeNode()
        bridge.node("irc").removeChild("join-quit-ignore-nicks")

        assertEquals(emptySet<String>(), bridge.toBridgeConfiguration().irc.joinQuitIgnoreNicks)
        assertFalse(bridge.node("irc", "join-quit-ignore-nicks").virtual())
        assertTrue(bridge.node("join-quit-ignore-nicks").virtual())
    }
}
