package dev.qewzdl.throughchunks.session;

import java.util.*;

final class TeleportVote {
    enum Result { IGNORED, UPDATED, CANCELLED, PASSED }

    private final Set<UUID> votes = new HashSet<>();
    private final Map<UUID, Long> lastAction = new HashMap<>();
    private Set<UUID> eligible = Set.of();
    private long deadline;
    private long id;
    private String initiator = "";

    static int required(int players) { return players / 2 + 1; }
    boolean active() { return !votes.isEmpty(); }
    int count() { return votes.size(); }
    boolean voted(UUID player) { return votes.contains(player); }
    String initiator() { return initiator; }
    long id() { return id; }
    long remaining(long now) { return active() ? Math.max(0, deadline - now) : 0; }

    boolean cancel() {
        if (!active()) return false;
        votes.clear();
        return true;
    }

    // Roster changes can only update or cancel the ballot, never authorize a transfer.
    boolean reconcile(Set<UUID> participants, long now) {
        boolean changed = !eligible.equals(participants);
        if (changed) {
            eligible = Set.copyOf(participants);
            lastAction.keySet().retainAll(eligible);
            votes.retainAll(eligible);
        }
        if (now >= deadline && cancel()) return true;
        return changed;
    }

    Result press(UUID player, String name, long now, int duration) {
        if (!eligible.contains(player)) return Result.IGNORED;
        Long previous = lastAction.get(player);
        if (previous != null && now - previous < 350_000_000L) return Result.IGNORED;
        lastAction.put(player, now);
        if (now >= deadline) cancel();
        if (eligible.size() == 1) {
            cancel();
            return Result.PASSED;
        }
        if (votes.remove(player)) return active() ? Result.UPDATED : Result.CANCELLED;
        if (!active()) {
            id++;
            initiator = name;
            deadline = now + duration * 1_000_000_000L;
        }
        votes.add(player);
        if (count() < required(eligible.size())) return Result.UPDATED;
        cancel();
        return Result.PASSED;
    }
}
