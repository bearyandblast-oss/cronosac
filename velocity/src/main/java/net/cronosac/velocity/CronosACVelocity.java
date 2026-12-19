package net.cronosac.velocity;

import com.google.inject.Inject;
import com.velocitypowered.api.event.Subscribe;
import com.velocitypowered.api.event.connection.PluginMessageEvent;
import com.velocitypowered.api.event.proxy.ProxyInitializeEvent;
import com.velocitypowered.api.plugin.Plugin;
import com.velocitypowered.api.proxy.ProxyServer;
import com.velocitypowered.api.proxy.ServerConnection;
import com.velocitypowered.api.proxy.messages.ChannelIdentifier;
import com.velocitypowered.api.proxy.messages.MinecraftChannelIdentifier;
import java.io.IOException;
import net.cronosac.common.AlertMessage;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.slf4j.Logger;

@Plugin(id = "cronosac", name = "CronosAC", version = "1.0.0")
public final class CronosACVelocity {
    private static final ChannelIdentifier ALERT_CHANNEL = MinecraftChannelIdentifier.from("cronosac:alert");
    private final ProxyServer server;
    private final Logger logger;

    @Inject
    public CronosACVelocity(ProxyServer server, Logger logger) {
        this.server = server;
        this.logger = logger;
    }

    @Subscribe
    public void onProxyInitialization(ProxyInitializeEvent event) {
        server.getChannelRegistrar().register(ALERT_CHANNEL);
        logger.info("CronosAC Velocity bridge enabled.");
    }

    @Subscribe
    public void onPluginMessage(PluginMessageEvent event) {
        if (!event.getIdentifier().equals(ALERT_CHANNEL) || !(event.getSource() instanceof ServerConnection source)) {
            return;
        }
        event.setResult(PluginMessageEvent.ForwardResult.handled());
        try {
            AlertMessage alert = AlertMessage.decode(event.getData());
            String sourceServer = source.getServerInfo().getName();
            server.getAllPlayers().stream()
                    .filter(player -> player.hasPermission("cronosac.staff"))
                    .filter(player -> player.getCurrentServer()
                            .map(connection -> !connection.getServerInfo().getName().equals(sourceServer))
                            .orElse(false))
                    .forEach(player -> player.sendMessage(networkAlert(alert)));
        } catch (IOException exception) {
            logger.warn("Discarded malformed CronosAC alert message.", exception);
        }
    }

    private Component networkAlert(AlertMessage alert) {
        return Component.text("[", NamedTextColor.GRAY)
                .append(Component.text("Cronos", NamedTextColor.GOLD).decorate(TextDecoration.BOLD))
                .append(Component.text("AC", NamedTextColor.WHITE).decorate(TextDecoration.BOLD))
                .append(Component.text("] ", NamedTextColor.GRAY))
                .append(Component.text(alert.player(), NamedTextColor.WHITE))
                .append(Component.text(" Ha fallito ", NamedTextColor.GRAY))
                .append(Component.text(alert.check(), NamedTextColor.WHITE))
                .append(Component.text(" " + alert.details() + " ", NamedTextColor.GRAY))
                .append(Component.text("[", NamedTextColor.GRAY))
                .append(Component.text("TP", NamedTextColor.AQUA)
                        .clickEvent(ClickEvent.runCommand("/join " + alert.player()))
                        .hoverEvent(Component.text("Teletrasportati dal giocatore", NamedTextColor.AQUA)))
                .append(Component.text("]", NamedTextColor.GRAY));
    }
}
