/*
 * This file is part of Dis4IRC.
 *
 * Copyright (c) Dis4IRC contributors
 *
 * MIT License
 */

package io.zachbr.dis4irc.bridge.pier.irc

import net.engio.mbassy.listener.Handler
import org.kitteh.irc.client.library.event.client.ClientReceiveNumericEvent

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
 * without authenticating if it fails, so this is the only place a failure shows up.
 */
class IrcSaslListener(private val pier: IrcPier) {
    private val logger = pier.logger

    @Handler
    fun onNumeric(event: ClientReceiveNumericEvent) {
        // the first parameter is our own nick
        val text = event.parameters.drop(1).joinToString(" ")
        when (event.numeric) {
            RPL_LOGGEDIN, RPL_SASLSUCCESS -> logger.info("IRC SASL: $text")
            ERR_NICKLOCKED, ERR_SASLFAIL, ERR_SASLTOOLONG -> logger.error("IRC SASL authentication failed: $text")
            ERR_SASLABORTED, ERR_SASLALREADY, RPL_SASLMECHS -> logger.warn("IRC SASL: $text")
        }
    }
}
