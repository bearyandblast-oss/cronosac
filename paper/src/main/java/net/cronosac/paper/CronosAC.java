package net.cronosac.paper;

import java.io.IOException;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.cronosac.common.AlertMessage;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.GameMode;

public final class CronosAC extends JavaPlugin implements Listener {
    private static final String ALERT_CHANNEL = "cronosac:alert";
    private final Map<UUID, PlayerState> playerStates = new HashMap<>();
    private final Set<UUID> alertsDisabled = new HashSet<>();

    @Override
    public void onEnable() {
        saveDefaultConfig();
        getServer().getMessenger().registerOutgoingPluginChannel(this, ALERT_CHANNEL);
        getServer().getPluginManager().registerEvents(this, this);
        getLogger().info("CronosAC enabled with the " + getConfig().getString("profile", "survival") + " profile.");
    }

    @Override
    public void onDisable() {
        getServer().getMessenger().unregisterOutgoingPluginChannel(this, ALERT_CHANNEL);
        playerStates.clear();
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onMove(PlayerMoveEvent event) {
        Location from = event.getFrom();
        Location to = event.getTo();
        Player player = event.getPlayer();
        if (to == null || !from.getWorld().equals(to.getWorld()) || isExempt(player)) {
            resetMovementState(player);
            return;
        }
        if (from.getX() == to.getX() && from.getY() == to.getY() && from.getZ() == to.getZ()) {
            return;
        }

        PlayerState state = state(player);
        long now = System.currentTimeMillis();
        checkTimer(player, state, now);

        if (isEnabled(CheckType.SPEED) && isNormalMovementContext(player)) {
            double dx = to.getX() - from.getX();
            double dz = to.getZ() - from.getZ();
            double horizontal = Math.hypot(dx, dz);
            double maximum = getConfig().getDouble("checks.speed.max-horizontal-per-tick", 0.88);
            if (horizontal > maximum) {
                if (++state.speedBuffer >= 3) {
                    flag(player, CheckType.SPEED, "horizontal=" + format(horizontal));
                    state.speedBuffer = 1;
                }
            } else {
                state.speedBuffer = Math.max(0, state.speedBuffer - 1);
            }
        }

        if (isEnabled(CheckType.FLIGHT) && isNormalMovementContext(player)) {
            if (player.isOnGround() || to.getY() < from.getY() - 0.08) {
                state.airTicks = 0;
                state.flightBuffer = Math.max(0, state.flightBuffer - 1);
            } else if (++state.airTicks > getConfig().getInt("checks.flight.max-air-ticks", 32)
                    && Math.abs(to.getY() - from.getY()) < 0.015) {
                if (++state.flightBuffer >= 2) {
                    flag(player, CheckType.FLIGHT, "airTicks=" + state.airTicks);
                    state.flightBuffer = 0;
                }
            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDamage(EntityDamageByEntityEvent event) {
        if (!(event.getDamager() instanceof Player player) || !(event.getEntity() instanceof LivingEntity target)
                || isExempt(player)) {
            return;
        }
        PlayerState state = state(player);
        long now = System.currentTimeMillis();
        if (isEnabled(CheckType.REACH)) {
            double distance = player.getEyeLocation().distance(target.getBoundingBox().getCenter().toLocation(target.getWorld()));
            double maximum = getConfig().getDouble("checks.reach.max-distance", 3.65);
            if (distance > maximum) {
                flag(player, CheckType.REACH, "distance=" + format(distance));
            }
        }
        if (isEnabled(CheckType.KILLAURA)) {
            addRecent(state.attackTimes, now);
            int attacks = state.attackTimes.size();
            if (attacks > getConfig().getInt("checks.killaura.max-attacks-per-second", 16)) {
                flag(player, CheckType.KILLAURA, "attacksPerSecond=" + attacks);
            }
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onInteract(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND
                || event.getAction() != Action.RIGHT_CLICK_BLOCK || event.getClickedBlock() == null
                || !isEnabled(CheckType.BLOCKREACH) || isExempt(event.getPlayer())) {
            return;
        }
        Location center = event.getClickedBlock().getLocation().add(0.5, 0.5, 0.5);
        double distance = event.getPlayer().getEyeLocation().distance(center);
        double maximum = getConfig().getDouble("checks.blockreach.max-distance", 5.2);
        if (distance > maximum) {
            flag(event.getPlayer(), CheckType.BLOCKREACH, "distance=" + format(distance));
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        playerStates.remove(event.getPlayer().getUniqueId());
        alertsDisabled.remove(event.getPlayer().getUniqueId());
    }

    private void checkTimer(Player player, PlayerState state, long now) {
        if (!isEnabled(CheckType.TIMER) || isExempt(player)) {
            return;
        }
        addRecent(state.movementTimes, now);
        int moves = state.movementTimes.size();
        if (moves > getConfig().getInt("checks.timer.max-moves-per-second", 25)) {
            flag(player, CheckType.TIMER, "movesPerSecond=" + moves);
            state.movementTimes.clear();
        }
    }

    private void addRecent(java.util.Deque<Long> times, long now) {
        times.addLast(now);
        while (!times.isEmpty() && now - times.peekFirst() > 1_000) {
            times.removeFirst();
        }
    }

    private boolean isNormalMovementContext(Player player) {
        return !player.isFlying() && !player.isGliding() && !player.isInsideVehicle()
                && !player.isSwimming() && !player.isClimbing()
                && !player.isInWater() && !player.isInLava()
                && player.getPotionEffect(org.bukkit.potion.PotionEffectType.LEVITATION) == null
                && player.getPotionEffect(org.bukkit.potion.PotionEffectType.SLOW_FALLING) == null;
    }

    private boolean isExempt(Player player) {
        return player.hasPermission("cronosac.bypass")
                || player.getGameMode() == GameMode.CREATIVE
                || player.getGameMode() == GameMode.SPECTATOR;
    }

    private void resetMovementState(Player player) {
        PlayerState state = playerStates.get(player.getUniqueId());
        if (state != null) {
            state.airTicks = 0;
            state.speedBuffer = 0;
            state.flightBuffer = 0;
            state.movementTimes.clear();
        }
    }

    private PlayerState state(Player player) {
        return playerStates.computeIfAbsent(player.getUniqueId(), ignored -> new PlayerState());
    }

    private boolean isEnabled(CheckType check) {
        return getConfig().getBoolean("checks." + check.key() + ".enabled", true);
    }

    private void flag(Player player, CheckType check, String details) {
        int violations = state(player).addViolation(check);
        int threshold = Math.max(1, getConfig().getInt("alerts.alert-at-violations", 3));
        if (violations % threshold != 0) {
            return;
        }
        double tps = Bukkit.getServer().getTPS()[0];
        String fullDetails = details + " VL=" + violations + " TPS=" + format(tps);
        AlertMessage alert = new AlertMessage(player.getName(), check.displayName(), fullDetails,
                player.getWorld().getName());
        for (Player staff : Bukkit.getOnlinePlayers()) {
            if (staff.hasPermission("cronosac.staff") && !alertsDisabled.contains(staff.getUniqueId())) {
                staff.sendMessage(localAlert(alert));
            }
        }
        try {
            player.sendPluginMessage(this, ALERT_CHANNEL, alert.encode());
        } catch (IOException exception) {
            getLogger().warning("Could not encode alert for " + player.getName() + ": " + exception.getMessage());
        }
    }

    private Component localAlert(AlertMessage alert) {
        return prefix()
                .append(Component.text(alert.player(), NamedTextColor.WHITE))
                .append(Component.text(" Ha fallito ", NamedTextColor.GRAY))
                .append(Component.text(alert.check(), NamedTextColor.WHITE))
                .append(Component.text(" (" + alert.details() + ") ", NamedTextColor.GRAY))
                .append(Component.text("[", NamedTextColor.GRAY))
                .append(Component.text("TP", NamedTextColor.AQUA)
                        .clickEvent(ClickEvent.runCommand("/tp " + alert.player())))
                .append(Component.text("]", NamedTextColor.GRAY));
    }

    private Component prefix() {
        return Component.text("[", NamedTextColor.GRAY)
                .append(Component.text("Cronos", NamedTextColor.GOLD).decorate(TextDecoration.BOLD))
                .append(Component.text("AC", NamedTextColor.WHITE).decorate(TextDecoration.BOLD))
                .append(Component.text("] ", NamedTextColor.GRAY));
    }

    private String format(double value) {
        return String.format(java.util.Locale.ROOT, "%.2f", value);
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission("cronosac.staff")) {
            sender.sendMessage(Component.text("Non hai il permesso.", NamedTextColor.RED));
            return true;
        }
        if (args.length == 0 || args[0].equalsIgnoreCase("help")) {
            sender.sendMessage(Component.text("/ac checks | toggle <check> | alerts | violations [player] | reload | tp <player>", NamedTextColor.GOLD));
            return true;
        }
        switch (args[0].toLowerCase(java.util.Locale.ROOT)) {
            case "checks" -> {
                for (CheckType check : CheckType.values()) {
                    sender.sendMessage(Component.text(check.displayName() + ": " + (isEnabled(check) ? "ON" : "OFF"),
                            isEnabled(check) ? NamedTextColor.GREEN : NamedTextColor.RED));
                }
            }
            case "toggle" -> {
                if (args.length < 2 || CheckType.fromKey(args[1]).isEmpty()) {
                    sender.sendMessage(Component.text("Uso: /ac toggle <check>", NamedTextColor.RED));
                    return true;
                }
                CheckType check = CheckType.fromKey(args[1]).orElseThrow();
                String path = "checks." + check.key() + ".enabled";
                getConfig().set(path, !isEnabled(check));
                saveConfig();
                sender.sendMessage(Component.text(check.displayName() + ": " + (isEnabled(check) ? "ON" : "OFF"),
                        NamedTextColor.GREEN));
            }
            case "alerts" -> {
                if (sender instanceof Player player) {
                    boolean enabled = alertsDisabled.remove(player.getUniqueId());
                    if (!enabled) {
                        alertsDisabled.add(player.getUniqueId());
                    }
                    sender.sendMessage(Component.text("Alert " + (enabled ? "attivati" : "disattivati"), NamedTextColor.GREEN));
                } else {
                    sender.sendMessage(Component.text("Comando disponibile solo in gioco.", NamedTextColor.RED));
                }
            }
            case "violations" -> showViolations(sender, args);
            case "reload" -> {
                reloadConfig();
                sender.sendMessage(Component.text("Configurazione CronosAC ricaricata.", NamedTextColor.GREEN));
            }
            case "tp" -> teleport(sender, args);
            default -> sender.sendMessage(Component.text("Comando sconosciuto. Usa /ac help.", NamedTextColor.RED));
        }
        return true;
    }

    private void showViolations(CommandSender sender, String[] args) {
        Player target;
        if (args.length < 2 && sender instanceof Player player) {
            target = player;
        } else if (args.length >= 2) {
            target = Bukkit.getPlayerExact(args[1]);
        } else {
            sender.sendMessage(Component.text("Uso: /ac violations <player>", NamedTextColor.RED));
            return;
        }
        if (target == null) {
            sender.sendMessage(Component.text("Giocatore non online.", NamedTextColor.RED));
            return;
        }
        PlayerState state = playerStates.get(target.getUniqueId());
        if (state == null || state.violations.isEmpty()) {
            sender.sendMessage(Component.text(target.getName() + " non ha violazioni registrate.", NamedTextColor.GREEN));
            return;
        }
        state.violations.forEach((check, count) ->
                sender.sendMessage(Component.text(target.getName() + " - " + check.displayName() + ": " + count, NamedTextColor.YELLOW)));
    }

    private void teleport(CommandSender sender, String[] args) {
        if (!(sender instanceof Player player) || args.length < 2) {
            sender.sendMessage(Component.text("Uso in gioco: /ac tp <player>", NamedTextColor.RED));
            return;
        }
        Player target = Bukkit.getPlayerExact(args[1]);
        if (target == null) {
            sender.sendMessage(Component.text("Il giocatore non è su questo server.", NamedTextColor.RED));
            return;
        }
        player.teleport(target);
    }
}
