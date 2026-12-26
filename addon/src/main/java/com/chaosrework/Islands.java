package com.chaosrework;

import com.brandon3055.draconicevolution.blocks.tileentity.TileChaosCrystal;
import com.brandon3055.draconicevolution.entity.guardian.DraconicGuardianEntity;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * Ce que chaque île retient d'une partie à l'autre : son Gardien a-t-il déjà été rencontré, quelle scène est en cours, et comment les
 * joueurs ont quitté le dernier combat. C'est là que se décide si un combat a été fui, ou si tout le monde est mort.
 */
public final class Islands extends SavedData {
    private static final String NAME = "chaosrework_islands";
    /** Au-delà, un joueur n'est plus au combat : la distance à laquelle DE lui retire la barre de vie. */
    static final double RANGE = 250;
    /** Mourir dans la minute qui suit sa sortie, c'est mourir au combat : tombé dans le vide, achevé en s'éloignant. */
    private static final int LAST_BREATH = 20 * 60;
    /** Laissé passer avant de prévenir celui qui s'éloigne : un aller-retour au bord ne dérange personne. */
    private static final int NOTICE = 20 * 4;

    /** Comment un joueur a quitté le combat. */
    public enum Exit { HERE, DEAD, LEFT, OFFLINE }

    static final class Member {
        Exit state = Exit.HERE;
        long since;
        boolean told;
    }

    public static final class Island {
        /** Le Gardien de cette île a déjà fait sa première apparition. */
        boolean met;
        /** Un combat y est en cours : tant qu'il l'est, on surveille qui part et comment. */
        boolean open;
        /** Il s'est rendormi après une fuite : tout recommence au prochain visiteur. */
        boolean asleep;
        /** Il est à l'agonie : plus personne ne peut fuir. */
        boolean dying;
        /** Apparition commencée et pas finie : elle est rejouée si le monde a été quitté au milieu. */
        Opening.Scene scene;
        /** Apparition demandée pour le prochain Gardien. */
        Opening.Scene next;
        final Map<UUID, Member> members = new HashMap<>();

        void close() {
            open = dying = false;
            members.clear();
        }
    }

    private final Map<Long, Island> islands = new HashMap<>();

    static Islands get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(new Factory<>(Islands::new, Islands::read, null), NAME);
    }

    static Island of(ServerLevel level, BlockPos origin) {
        Islands all = get(level);
        Island island = all.islands.get(origin.asLong());
        if (island == null) {
            island = new Island();
            // Partie commencée avant cette version : si le cristal se souvient d'une victoire, ce n'est pas une première fois.
            if (level.hasChunkAt(origin) && level.getBlockEntity(origin) instanceof TileChaosCrystal crystal) island.met = crystal.guardianDefeated.get();
            all.islands.put(origin.asLong(), island);
        }
        all.setDirty();
        return island;
    }

    // =====================================================================
    // Fuite, ou tout le monde mort ?
    // =====================================================================

    /** Le combat commence pour de bon. */
    static void opened(ServerLevel level, BlockPos origin) {
        Island island = of(level, origin);
        if (!island.open) island.members.clear();
        island.open = island.met = true;
        island.asleep = island.dying = false;
    }

    static void won(ServerLevel level, BlockPos origin) {
        Island island = of(level, origin);
        island.met = true;
        island.close();
        island.asleep = false;
        island.scene = null;
    }

    /** Une fois par seconde, même si l'île n'est plus chargée : les délais courent où que soient les joueurs. */
    static void tick(MinecraftServer server) {
        ServerLevel level = server.getLevel(Level.END);
        if (level == null || !level.tickRateManager().runsNormally() || level.getGameTime() % 20 != 0) return;
        Islands all = get(level);
        all.islands.forEach((key, island) -> {
            if (island.open) watch(server, level, all, BlockPos.of(key), island);
        });
    }

    private static ServerPlayer find(MinecraftServer server, ServerLevel level, UUID id) {
        return level.getPlayerByUUID(id) instanceof ServerPlayer p ? p : server.getPlayerList().getPlayer(id);
    }

    private static boolean near(ServerPlayer p, ServerLevel level, BlockPos origin, double radius) {
        double dx = p.getX() - origin.getX() - 0.5, dz = p.getZ() - origin.getZ() - 0.5;
        return p.level() == level && dx * dx + dz * dz <= radius * radius;
    }

    private static void watch(MinecraftServer server, ServerLevel level, Islands all, BlockPos origin, Island island) {
        long now = level.getGameTime();
        double arena = FightController.arenaRadius();
        for (ServerPlayer p : level.players()) if (p.isAlive() && !p.isSpectator() && near(p, level, origin, arena) && !island.members.containsKey(p.getUUID())) {
            Member m = new Member();
            m.since = now;
            island.members.put(p.getUUID(), m);
            all.setDirty();
        }
        boolean someone = false;
        for (Map.Entry<UUID, Member> e : island.members.entrySet()) {
            Member m = e.getValue();
            ServerPlayer p = find(server, level, e.getKey());
            Exit state = m.state;
            // Mort en mode extrême, on devient spectateur : ça reste une mort. Un spectateur qui regarde, lui, est encore là.
            if (p != null && p.isAlive() && near(p, level, origin, RANGE) && !(p.isSpectator() && state == Exit.DEAD)) state = Exit.HERE;
            else if (p != null && p.isDeadOrDying()) state = state == Exit.HERE ? Exit.DEAD : state;
            else if (p == null) state = state == Exit.HERE ? Exit.OFFLINE : state;
            else if (state == Exit.HERE || state == Exit.OFFLINE) state = Exit.LEFT;
            if (state != m.state) {
                m.state = state;
                m.since = now;
                m.told = false;
                all.setDirty();
            }
            someone |= state == Exit.HERE;
        }
        if (someone || !Config.FLEE_RESETS.get() || island.dying) return;
        for (Map.Entry<UUID, Member> e : island.members.entrySet()) {
            Member m = e.getValue();
            ServerPlayer p = find(server, level, e.getKey());
            if (m.state != Exit.LEFT || m.told || p == null || now - m.since < NOTICE) continue;
            m.told = true;
            long left = Math.max(1, FightController.seconds(Config.FLEE_DELAY.get()) - (now - m.since)) / 20;
            p.sendSystemMessage(Component.translatableWithFallback("fight.betterchaosguardian.leaving", "You are leaving the fight: come back within %s, or the Guardian falls asleep and it all starts over.", time(left)).withStyle(ChatFormatting.GOLD));
        }
        if (!fled(island, now)) return;
        ChaosRework.LOGGER.info("[Better Chaos Guardian] Combat fui sur l'île en {} : le Gardien se rendort", origin.toShortString());
        for (UUID id : island.members.keySet()) {
            ServerPlayer p = find(server, level, id);
            if (p != null) p.sendSystemMessage(Component.translatableWithFallback("fight.betterchaosguardian.fled", "The Chaos Guardian has fallen back asleep. The next fight will start over.").withStyle(ChatFormatting.LIGHT_PURPLE));
        }
        island.close();
        island.asleep = true;
        all.setDirty();
    }

    /**
     * Fui : plus personne sur l'île, au moins un joueur en est parti vivant, et chacun a eu le temps de revenir. Si tous sont morts, ce
     * n'est jamais une fuite : le combat les attend là où il en était. Une déconnexion laisse plus de temps, au cas où elle n'est pas voulue.
     */
    static boolean fled(Island island, long now) {
        boolean alive = false;
        for (Member m : island.members.values()) {
            if (m.state == Exit.HERE) return false;
            long wait = m.state == Exit.OFFLINE ? FightController.seconds(Config.FLEE_OFFLINE.get() * 60) : FightController.seconds(Config.FLEE_DELAY.get());
            if (now - m.since < wait) return false;
            alive |= m.state != Exit.DEAD;
        }
        return alive;
    }

    /** Un joueur meurt, où que ce soit. */
    static void died(ServerPlayer player) {
        ServerLevel level = player.server.getLevel(Level.END);
        if (level == null) return;
        Islands all = get(level);
        long now = level.getGameTime();
        for (Map.Entry<Long, Island> e : all.islands.entrySet()) {
            Member m = e.getValue().open ? e.getValue().members.get(player.getUUID()) : null;
            if (m == null) continue;
            boolean there = near(player, level, BlockPos.of(e.getKey()), RANGE);
            if (!there && m.state != Exit.HERE && !(m.state == Exit.LEFT && now - m.since <= LAST_BREATH)) continue;
            m.state = Exit.DEAD;
            m.since = now;
            all.setDirty();
        }
    }

    private static Component time(long seconds) {
        return Component.literal(seconds < 60 ? seconds + " s" : seconds % 60 == 0 ? seconds / 60 + " min" : seconds / 60 + " min " + seconds % 60 + " s");
    }

    // =====================================================================
    // Sauvegarde
    // =====================================================================

    private static Opening.Scene scene(CompoundTag c, String key) {
        for (Opening.Scene s : Opening.Scene.values()) if (s.name().equals(c.getString(key))) return s;
        return null;
    }

    private static Islands read(CompoundTag tag, HolderLookup.Provider lookup) {
        Islands all = new Islands();
        for (Tag t : tag.getList("islands", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) t;
            Island island = new Island();
            island.met = c.getBoolean("met");
            island.open = c.getBoolean("open");
            island.asleep = c.getBoolean("asleep");
            island.dying = c.getBoolean("dying");
            island.scene = scene(c, "scene");
            island.next = scene(c, "next");
            for (Tag u : c.getList("members", Tag.TAG_COMPOUND)) {
                CompoundTag d = (CompoundTag) u;
                Member m = new Member();
                m.state = Exit.values()[Math.clamp(d.getInt("state"), 0, Exit.values().length - 1)];
                m.since = d.getLong("since");
                m.told = d.getBoolean("told");
                island.members.put(d.getUUID("id"), m);
            }
            all.islands.put(c.getLong("origin"), island);
        }
        return all;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider lookup) {
        ListTag list = new ListTag();
        islands.forEach((origin, island) -> {
            CompoundTag c = new CompoundTag();
            c.putLong("origin", origin);
            c.putBoolean("met", island.met);
            c.putBoolean("open", island.open);
            c.putBoolean("asleep", island.asleep);
            c.putBoolean("dying", island.dying);
            if (island.scene != null) c.putString("scene", island.scene.name());
            if (island.next != null) c.putString("next", island.next.name());
            ListTag members = new ListTag();
            island.members.forEach((id, m) -> {
                CompoundTag d = new CompoundTag();
                d.putUUID("id", id);
                d.putInt("state", m.state.ordinal());
                d.putLong("since", m.since);
                d.putBoolean("told", m.told);
                members.add(d);
            });
            c.put("members", members);
            list.add(c);
        });
        tag.put("islands", list);
        return tag;
    }
}
