/*
 * This file is part of Dis4IRC.
 *
 * Copyright (c) Dis4IRC contributors
 *
 * MIT License
 */

package io.zachbr.dis4irc.config

import org.junit.jupiter.api.Assertions.assertEquals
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
    fun testIgnoredNicksAreNormalizedAndScopedToIrc() {
        val bridge = bridgeNode()
        bridge.node("join-quit-ignore-nicks").setList(String::class.java, listOf("WrongScope"))
        bridge.node("irc", "join-quit-ignore-nicks")
            .setList(String::class.java, listOf(" SomeBot ", "SOMEBOT", "", "  ", "Regular"))

        assertEquals(setOf("somebot", "regular"), bridge.toBridgeConfiguration().irc.joinQuitIgnoreNicks)
    }
}
