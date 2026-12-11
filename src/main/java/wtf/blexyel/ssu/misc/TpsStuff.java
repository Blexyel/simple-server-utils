package wtf.blexyel.ssu.misc;

import java.util.LinkedList;
import java.util.List;
import java.util.concurrent.ForkJoinPool;
import java.util.concurrent.TimeUnit;
import net.minecraft.server.MinecraftServer;

public class TpsStuff {
  private static long lastTick = 0;

  private static final LinkedList<Float> history = new LinkedList<>();

  public static float MSPT(MinecraftServer server) {
    return (float) lastTick / 1000000;
  }

  public static float TPS(MinecraftServer server) {
    return (float) (Math.round((Math.min(20, 1000 / MSPT(server))) * 100.0) / 100.0);
  }

  // stupid code incoming
  public static void startPullHistoricalTPS(MinecraftServer server) {
    ForkJoinPool.commonPool()
        .scheduleAtFixedRate(
            () -> {
              synchronized (history) {
                history.addFirst(TPS(server));
                if (history.size() > 301) history.removeLast();
              }
            },
            0,
            1,
            TimeUnit.SECONDS); // Runs every 1 second
  }

  private static float getSecondsAgo(int sec) {
    synchronized (history) {
      return history.size() > sec ? history.get(sec) : -1f;
    }
  }

  public static List<Float> HistoricalTPS(MinecraftServer server) {
    return List.of(
        TPS(server),
        getSecondsAgo(5), // 5s ago
        getSecondsAgo(15), // 15s ago
        getSecondsAgo(30), // 30s ago
        getSecondsAgo(60), // 1m ago
        getSecondsAgo(300) // 5m ago
        );
  }

  public static void setLastTickSample(long tick) {
    lastTick = tick;
  }
}
