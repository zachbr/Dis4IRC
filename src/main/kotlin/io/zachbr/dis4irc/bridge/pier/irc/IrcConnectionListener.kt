/*
 * This file is part of Dis4IRC.
 *
 * Copyright (c) Dis4IRC contributors
 *
 * MIT License
 */

package io.zachbr.dis4irc.bridge.pier.irc

import net.engio.mbassy.listener.Handler
import org.kitteh.irc.client.library.event.client.ClientNegotiationCompleteEvent
import org.kitteh.irc.client.library.event.client.ClientReceiveCommandEvent
import org.kitteh.irc.client.library.event.client.ClientReceiveNumericEvent
import org.kitteh.irc.client.library.event.connection.ClientConnectionClosedEvent
import org.kitteh.irc.client.library.event.connection.ClientConnectionEstablishedEvent
import org.kitteh.irc.client.library.event.connection.ClientConnectionFailedEvent
import org.kitteh.irc.client.library.feature.filter.CommandFilter

private const val LAST_DISCONNECT_DELTA = 30_000 // ms
private const val NUM_DISCONNECT_THRESHOLD = 4

// "MOTD File is missing". Servers send it as an error, but it only means that there is no message of the day,
// and servers without one send it on every connection.
private const val ERR_NOMOTD = 422

class IrcConnectionListener(private val pier: IrcPier) {
    private val logger = pier.logger
    private var lastDisconnect = System.currentTimeMillis()
    private var numRecentDisconnects = -1

    @Volatile
    private var hasEverConnected = false

    @Handler
    fun onConnectionEstablished(event: ClientConnectionEstablishedEvent) {
        logger.info("Connected to IRC!")
        this.pier.runPostConnectTasks()
    }

    @Handler
    fun onConnectionClosed(event: ClientConnectionClosedEvent) {
        val cause = event.cause.toNullable()
        // As of this writing and KICL 9.0.0, the cause is always `null`. If the server reported the reason it is
        // closing the connection, it would correspond to a call to the `onServerError` callback below. That
        // callback could happen before or after this `ClientConnectionClosedEvent`.
        //
        // The API allows for a cause, so we log it if it is provided in case this starts happening in the future.
        logger.warn(if (cause == null) "IRC connection closed" else "IRC connection closed: $cause")

        val now = System.currentTimeMillis()
        val shouldReconnect: Boolean
        if (now - lastDisconnect < LAST_DISCONNECT_DELTA) {
            numRecentDisconnects++

            shouldReconnect = numRecentDisconnects <= NUM_DISCONNECT_THRESHOLD
            logger.debug("Reconnect: $shouldReconnect, numRecentDisconnects: $numRecentDisconnects")
        } else {
            numRecentDisconnects = 0
            shouldReconnect = true
            logger.debug("RESET: Reconnect: $shouldReconnect, numRecentDisconnects: $numRecentDisconnects")
        }

        lastDisconnect = now
        event.setAttemptReconnect(shouldReconnect)
        if (!shouldReconnect) {
            this.pier.signalShutdown(inErr = true) // a disconnected bridge is a worthless bridge
        }
    }

    /**
     * An ERROR command message is the most common way for a server to explain the reason right before it
     * closes the connection.
     */
    @CommandFilter("ERROR")
    @Handler
    fun onServerError(event: ClientReceiveCommandEvent) {
        logger.warn("IRC server sent ERROR: ${event.parameters.joinToString(" ")}")
    }

    /**
     * Logs every error reply (numerics 400-599) from the server, except [ERR_NOMOTD]. Nothing else logs them, but
     * they often explain why the bridge isn't working, e.g. a ban (465) or failing to join a channel (474: banned
     * from the channel).
     *
     * E.g., in the case of Libera banning an IP, `onServerError` gets "Closing Link: 192.0.2.1 (*** Banned )",
     * while the 465 message is more user-friendly, mentioning "You are banned from this server- SASL authentication
     * to a verified NickServ account is required".
     */
    @Handler
    fun onErrorNumeric(event: ClientReceiveNumericEvent) {
        if (event.numeric in 400..599 && event.numeric != ERR_NOMOTD) {
            // the first parameter is our own nick
            logger.warn("IRC server error ${event.numeric}: ${event.parameters.drop(1).joinToString(" ")}")
        }
    }

    @Handler
    fun onNegotiationComplete(event: ClientNegotiationCompleteEvent) {
        hasEverConnected = true
    }

    @Handler
    fun onConnectionFailed(event: ClientConnectionFailedEvent) {
        val cause = event.cause.toNullable()
        logger.debug("IRC connection failure", cause)

        if (hasEverConnected) {
            logger.warn("Unable to reconnect to IRC, will retry: $cause")
            return
        }

        logger.error("Unable to connect to IRC, check the server settings: $cause")
        event.setAttemptReconnect(false)
        this.pier.signalShutdown(inErr = true)
    }
}
