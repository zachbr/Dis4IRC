/*
 * This file is part of Dis4IRC.
 *
 * Copyright (c) Dis4IRC contributors
 *
 * MIT License
 */

package io.zachbr.dis4irc.config

import io.zachbr.dis4irc.bridge.IrcSaslConfiguration
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertThrows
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

    @Test
    fun testSaslIsOffByDefault() {
        assertNull(bridgeNode().toBridgeConfiguration().irc.sasl)

        val emptySasl = bridgeNode()
        emptySasl.node("irc", "sasl").set(emptyMap<String, String>())
        assertNull(emptySasl.toBridgeConfiguration().irc.sasl)
    }

    @Test
    fun testSaslCredentials() {
        val bridge = bridgeNode()
        bridge.node("irc", "sasl", "account").set("account")
        bridge.node("irc", "sasl", "password").set("secret")

        val irc = bridge.toBridgeConfiguration().irc
        assertEquals(IrcSaslConfiguration("account", "secret"), irc.sasl)
        assertFalse(irc.toString().contains("secret"))
        assertFalse(irc.toLoggable().contains("secret"))
    }

    @Test
    fun testSaslRequiresAccountAndPassword() {
        val accountOnly = bridgeNode()
        accountOnly.node("irc", "sasl", "account").set("account")
        assertThrows(IllegalArgumentException::class.java) { accountOnly.toBridgeConfiguration() }

        val passwordOnly = bridgeNode()
        passwordOnly.node("irc", "sasl", "password").set("secret")
        assertThrows(IllegalArgumentException::class.java) { passwordOnly.toBridgeConfiguration() }

        val misspelled = bridgeNode()
        misspelled.node("irc", "sasl", "acount").set("account")
        misspelled.node("irc", "sasl", "pasword").set("secret")
        assertThrows(IllegalArgumentException::class.java) { misspelled.toBridgeConfiguration() }

        val notABlock = bridgeNode()
        notABlock.node("irc", "sasl").set(true)
        assertThrows(IllegalArgumentException::class.java) { notABlock.toBridgeConfiguration() }
    }

    @Test
    fun testPasswordsWithoutSsl() {
        // SASL is new, so it can require the opt-in
        val sasl = bridgeNode()
        sasl.node("irc", "use-ssl").set(false)
        sasl.node("irc", "sasl", "account").set("account")
        sasl.node("irc", "sasl", "password").set("secret")
        assertThrows(IllegalArgumentException::class.java) { sasl.toBridgeConfiguration() }
        sasl.node("irc", "allow-passwords-without-ssl").set(true)
        assertEquals(IrcSaslConfiguration("account", "secret"), sasl.toBridgeConfiguration().irc.sasl)

        // irc.password only gets a warning, so that existing configs keep working
        val pass = bridgeNode()
        pass.node("irc", "use-ssl").set(false)
        pass.node("irc", "password").set("secret")
        assertEquals("secret", pass.toBridgeConfiguration().irc.password)
    }
}
