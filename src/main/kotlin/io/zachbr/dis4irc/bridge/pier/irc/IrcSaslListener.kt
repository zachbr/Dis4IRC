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
import org.kitteh.irc.client.library.event.client.ClientReceiveNumericEvent
import org.kitteh.irc.client.library.event.connection.ClientConnectionEstablishedEvent

// https://ircv3.net/specs/extensions/sasl-3.1
private const val RPL_LOGGEDIN = 900
private const val ERR_NICKLOCKED = 902
private const val RPL_SASLSUCCESS = 903
private const val ERR_SASLFAIL = 904
private const val ERR_SASLTOOLONG = 905
private const val ERR_SASLABORTED = 906
private const val ERR_SASLALREADY = 907
private const val RPL_SASLMECHS = 908

/**
 * Logs the outcome of SASL authentication. The IRC library handles SASL itself and continues
 * without authenticating if it fails or if the server doesn't offer SASL PLAIN, so this is the
 * only place either shows up.
 */
class IrcSaslListener(private val pier: IrcPier) {
    private val logger = pier.logger
    /**
     * Whether the server sent any SASL reply on the current connection. Volatile because the IRC
     * library fires connection events and server replies on different threads.
     */
    @Volatile private var gotSaslReply = false

    @Handler
    fun onConnectionEstablished(event: ClientConnectionEstablishedEvent) {
        // Every connection does SASL anew. Forget replies from earlier connections, or one of them
        // would hide a reconnect that skipped SASL.
        gotSaslReply = false
    }

    @Handler
    fun onNumeric(event: ClientReceiveNumericEvent) {
        // the first parameter is our own nick
        val text = event.parameters.drop(1).joinToString(" ")
        when (event.numeric) {
            RPL_LOGGEDIN, RPL_SASLSUCCESS -> logger.info("IRC SASL: $text")
            ERR_NICKLOCKED, ERR_SASLFAIL, ERR_SASLTOOLONG -> logger.error("IRC SASL authentication failed: $text")
            ERR_SASLABORTED, ERR_SASLALREADY, RPL_SASLMECHS -> logger.warn("IRC SASL: $text")
            else -> return
        }
        gotSaslReply = true
    }

    @Handler
    fun onRegistrationComplete(event: ClientNegotiationCompleteEvent) {
        // Registration only completes after capability negotiation, which the IRC library keeps
        // open until SASL is done. So if there was no SASL reply by now, SASL never started.
        if (!gotSaslReply) {
            logger.error("IRC SASL authentication never happened, so the bridge is not logged in. " +
                    "The server may not offer SASL PLAIN.")
        }
    }
}
