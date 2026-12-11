package wtf.blexyel.ssu;

import static wtf.blexyel.ssu.misc.TpsStuff.startPullHistoricalTPS;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.gamerule.v1.GameRuleBuilder;
import net.fabricmc.fabric.api.message.v1.ServerMessageDecoratorEvent;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.fabric.api.permission.v1.PermissionPredicates;
import net.minecraft.commands.Commands;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.PermissionLevel;
import net.minecraft.world.clock.ServerClockManager;
import net.minecraft.world.clock.WorldClock;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.gamerules.GameRule;
import net.minecraft.world.level.gamerules.GameRuleCategory;
import net.minecraft.world.level.gamerules.GameRules;
import org.jetbrains.annotations.NotNull;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import wtf.blexyel.ssu.commands.ModListCommand;
import wtf.blexyel.ssu.commands.TpsCommand;
import wtf.blexyel.ssu.misc.TpsStuff;
import wtf.blexyel.ssu.network.HistoricalTpsPayload;
import wtf.blexyel.ssu.network.SSUPayload;
import wtf.blexyel.ssu.network.TpsPayload;

public class SimpleServerUtils implements ModInitializer {
  public static final String MOD_ID = "ssu";
  public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

  // ### Game Rules ### //
  public static final GameRule<Boolean> TIMESYNC_ENABLED =
      GameRuleBuilder.forBoolean(false)
          .category(GameRuleCategory.MISC)
          .buildAndRegister(
              Identifier.fromNamespaceAndPath(SimpleServerUtils.MOD_ID, "timesync_enabled"));

  public static final GameRule<Integer> TIMESYNC_OFFSET =
      GameRuleBuilder.forInteger(0)
          .category(GameRuleCategory.MISC)
          .buildAndRegister(
              Identifier.fromNamespaceAndPath(SimpleServerUtils.MOD_ID, "timesync_offset"));

  public static final GameRule<Boolean> TEXT_DECORATION =
      GameRuleBuilder.forBoolean(true)
          .category(GameRuleCategory.MISC)
          .buildAndRegister(
              Identifier.fromNamespaceAndPath(SimpleServerUtils.MOD_ID, "text_decoration"));

  // ### Game Rules ### //
  @Override
  public void onInitialize() {
    // ### Message Decoration ### //
    ServerMessageDecoratorEvent.EVENT.register(
        ServerMessageDecoratorEvent.STYLING_PHASE,
        (sender, message) -> {
          if (sender != null && !message.getString().isEmpty()) {
            if (!sender.checkPermission(
                Identifier.parse("ssu.misc.text_decoration"), PermissionLevel.MODERATORS)) {
              return Component.literal(message.getString());
            }

            if (!sender.level().getGameRules().get(SimpleServerUtils.TEXT_DECORATION))
              return Component.literal(message.copy().getString());

            return Component.literal(
                message.copy().getString().replaceAll("&([0-9a-fk-or])", "§$1"));
          }

          return message;
        });
    // ### Message Decoration ### //
    // ### Command Registration ### //
    CommandRegistrationCallback.EVENT.register(
        (dispatcher, registryAccess, environment) -> {
          dispatcher.register(
              Commands.literal("ml")
                  .requires(
                      PermissionPredicates.require(
                          Identifier.parse("ssu.command.modlist"), PermissionLevel.MODERATORS))
                  .executes(ModListCommand::command));
          dispatcher.register(
              Commands.literal("modlist")
                  .requires(
                      PermissionPredicates.require(
                          Identifier.parse("ssu.command.modlist"), PermissionLevel.MODERATORS))
                  .executes(ModListCommand::command));
          /*
          dispatcher.register(
              Commands.literal("thor")
                  .then(
                      Commands.argument("target", EntityArgument.entity())
                          .executes(ThorCommand::command)
                          .requires(
                              source ->
                                  source
                                      .permissions()
                                      .hasPermission(Permissions.COMMANDS_MODERATOR))));
          */
          dispatcher.register(
              Commands.literal("tps")
                  .requires(
                      PermissionPredicates.require(
                          Identifier.parse("ssu.command.tps"), PermissionLevel.MODERATORS))
                  .executes(TpsCommand::command));
        });
    // ### Command Registration ### //

    // ### Time Syncing ### //
    ServerTickEvents.END_LEVEL_TICK.register(
        level -> {
          GameRules gamerules = level.getGameRules();
          boolean isTimeSyncEnabled = gamerules.get(SimpleServerUtils.TIMESYNC_ENABLED);
          if (level.getServer().overworld() == level && isTimeSyncEnabled) {
            if (gamerules.get(GameRules.ADVANCE_TIME)) {
              gamerules.set(GameRules.ADVANCE_TIME, false, level.getServer());
            }
            // long time = server.getLevelData().getGameTime();
            Holder<@NotNull DimensionType> dimensionType = level.dimensionTypeRegistration();
            Optional<Holder<@NotNull WorldClock>> clock = dimensionType.value().defaultClock();
            ServerClockManager clockmanager = level.clockManager();
            if (clock.isEmpty()) return;
            int offset =
                Math.clamp(level.getGameRules().get(SimpleServerUtils.TIMESYNC_OFFSET), -12, 12);
            ZoneOffset zonedOffset = ZoneOffset.ofHours(offset);
            OffsetDateTime now = OffsetDateTime.now(zonedOffset);
            int totalSeconds = ((now.getHour() * 60) + now.getMinute()) * 60 + now.getSecond();
            int ticks = (((totalSeconds * 24000) / 86400) + 18000) % 24000;
            long time = clockmanager.getInstance(clock.get()).totalTicks();
            long dayCounter = (long) (Math.floor((double) time / 24000)) * 24000;
            clockmanager.setTotalTicks(clock.get(), dayCounter + ticks);
          }
        });
    // ### Time Syncing ### //
    // ### Networking ### //
    PayloadTypeRegistry.clientboundPlay().register(TpsPayload.TYPE, TpsPayload.CODEC);
    PayloadTypeRegistry.clientboundPlay().register(HistoricalTpsPayload.TYPE, HistoricalTpsPayload.CODEC);
    PayloadTypeRegistry.clientboundPlay().register(SSUPayload.TYPE, SSUPayload.CODEC);

    ServerLifecycleEvents.SERVER_STARTED.register(TpsStuff::startPullHistoricalTPS);
    ServerTickEvents.END_SERVER_TICK.register(
        server -> {
          TpsPayload payload = new TpsPayload(TpsStuff.TPS(server));
          HistoricalTpsPayload historicalTpsPayload = new HistoricalTpsPayload(TpsStuff.HistoricalTPS(server));

          for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            ServerPlayNetworking.send(player, payload);
            ServerPlayNetworking.send(player, historicalTpsPayload);
          }
        });
    ServerPlayerEvents.JOIN.register(
        serverPlayer -> {
          SSUPayload payload = new SSUPayload(true);

          ServerPlayNetworking.send(serverPlayer, payload);
        });
    // ### Networking ### //
  }
}
