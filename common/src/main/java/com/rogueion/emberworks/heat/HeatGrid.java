package com.rogueion.emberworks.heat;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

/**
 * Every heat network in one dimension. Conduits and devices join, split and unload here, and heat is never
 * gained or lost while they do.
 *
 * <p>A device is anything on the network that isn't a conduit, such as a Firebox or a Crusher. Heat never passes
 * through a device, and each one belongs to a single network.
 *
 * <p>Positions are plain longs, so nothing in here needs Minecraft.
 */
public final class HeatGrid {
    /** How long a device takes to cool once it is off the network. */
    public static final int COOLING_TICKS = 200;

    @FunctionalInterface
    public interface Neighbors {
        /** The six positions touching this one. */
        long[] of(long pos);
    }

    /** A device with no network. It cools steadily and, unless it was cut off, joins the next conduit placed by it. */
    private static final class Loose {
        double temperature;
        final double step;
        final boolean cutOff;

        Loose(double temperature, boolean cutOff) {
            this.temperature = temperature;
            this.step = Math.max(0, temperature - HeatNetwork.AMBIENT) / COOLING_TICKS;
            this.cutOff = cutOff;
        }
    }

    private final Neighbors neighbors;
    private final Consumer<HeatNetwork> onBandChanged;

    private final Map<Long, HeatNetwork> conduits = new HashMap<>();
    private final Map<Long, HeatNetwork> devices = new HashMap<>();
    private final Map<Long, Loose> loose = new HashMap<>();
    private final Set<HeatNetwork> networks = new LinkedHashSet<>();

    /** @param onBandChanged called when a network needs its glow updated */
    public HeatGrid(Neighbors neighbors, Consumer<HeatNetwork> onBandChanged) {
        this.neighbors = neighbors;
        this.onBandChanged = onBandChanged;
    }

    public void tick() {
        for (HeatNetwork network : List.copyOf(networks)) {
            if (network.tick()) onBandChanged.accept(network);
        }
        for (Loose device : loose.values()) {
            device.temperature = Math.max(HeatNetwork.AMBIENT, device.temperature - device.step);
        }
    }

    /** The network a conduit or device is on, or null. */
    public HeatNetwork networkAt(long pos) {
        HeatNetwork network = conduits.get(pos);
        return network != null ? network : devices.get(pos);
    }

    public double temperatureAt(long pos) {
        HeatNetwork network = networkAt(pos);
        if (network != null) return network.temperature();
        Loose device = loose.get(pos);
        return device != null ? device.temperature : HeatNetwork.AMBIENT;
    }

    public Set<HeatNetwork> networks() {
        return Collections.unmodifiableSet(networks);
    }

    /** Adds a conduit that was just placed or loaded, joining every network it touches. */
    public void addConduit(long pos, double temperature) {
        if (conduits.containsKey(pos)) return;
        if (devices.containsKey(pos) || loose.containsKey(pos)) remove(pos);

        HeatNetwork joined = null;
        boolean mixed = false;
        long[] around = neighbors.of(pos);
        for (long side : around) {
            HeatNetwork next = conduits.get(side);
            if (next == null || next == joined) continue;
            mixed |= joined != null && joined.band() != next.band();
            joined = joined == null ? next : merge(joined, next);
        }
        if (joined == null) {
            joined = new HeatNetwork();
            networks.add(joined);
        }
        joined.addConduit(pos, temperature);
        conduits.put(pos, joined);

        for (long side : around) {
            Loose device = loose.get(side);
            if (device == null || device.cutOff) continue;
            loose.remove(side);
            joined.addDevice(side, device.temperature);
            devices.put(side, joined);
        }
        // Two networks that glowed differently now have to match, even if the joined one keeps its band.
        if (joined.updateBand() || mixed) onBandChanged.accept(joined);
    }

    /** Adds a device that was just placed, loaded or repaired. It joins the first conduit it touches. */
    public void addDevice(long pos, double temperature) {
        if (devices.containsKey(pos)) return;
        if (conduits.containsKey(pos)) remove(pos);

        loose.remove(pos);
        if (!connect(pos, temperature)) loose.put(pos, new Loose(temperature, false));
    }

    /** Takes a cracked machine off the network until {@link #addDevice} is called again. */
    public void cutOff(long pos) {
        double temperature = temperatureAt(pos);
        HeatNetwork network = devices.remove(pos);
        if (network == null && !loose.containsKey(pos)) return;
        if (network != null) network.removeDevice(pos);
        loose.put(pos, new Loose(temperature, true));
    }

    public double remove(long pos) {
        return removeAll(List.of(pos)).getOrDefault(pos, HeatNetwork.AMBIENT);
    }

    /**
     * Removes everything given and returns the temperature each one had. Used for broken blocks, and for a whole
     * unloading chunk at once so its networks are only searched one time. Save the temperatures, and pass them back
     * in when the chunk loads.
     */
    public Map<Long, Double> removeAll(Collection<Long> positions) {
        Map<Long, Double> temperatures = new HashMap<>();
        Set<HeatNetwork> cut = new LinkedHashSet<>();

        for (long pos : positions) {
            Loose off = loose.remove(pos);
            if (off != null) {
                temperatures.put(pos, off.temperature);
                continue;
            }
            HeatNetwork network = devices.remove(pos);
            if (network != null) {
                temperatures.put(pos, network.temperature());
                network.removeDevice(pos);
                continue;
            }
            network = conduits.remove(pos);
            if (network != null) {
                temperatures.put(pos, network.temperature());
                network.removeConduit(pos);
                cut.add(network);
            }
        }
        cut.forEach(this::split);
        return temperatures;
    }

    private HeatNetwork merge(HeatNetwork a, HeatNetwork b) {
        HeatNetwork big = a.conduits.size() >= b.conduits.size() ? a : b;
        HeatNetwork small = big == a ? b : a;
        for (long pos : small.conduits) conduits.put(pos, big);
        for (long pos : small.devices) devices.put(pos, big);
        big.absorb(small);
        networks.remove(small);
        return big;
    }

    /** Checks whether a network that lost conduits is still in one piece, and makes new networks if it isn't. */
    private void split(HeatNetwork network) {
        double temperature = network.temperature();
        List<Set<Long>> pieces = pieces(network.conduits);

        // Devices left with no conduit of this network beside them come off it.
        List<Long> stranded = new ArrayList<>();
        for (long device : network.devices) {
            if (!touches(device, network)) stranded.add(device);
        }
        for (long device : stranded) {
            network.removeDevice(device);
            devices.remove(device);
        }

        if (pieces.isEmpty()) {
            networks.remove(network);
        } else {
            // The largest piece stays as it is, so breaking the end off a long line moves almost nothing.
            Set<Long> largest = Collections.max(pieces, Comparator.comparingInt(Set::size));
            for (Set<Long> piece : pieces) {
                if (piece != largest) breakOff(network, piece, temperature);
            }
        }
        for (long device : stranded) {
            if (!connect(device, temperature)) loose.put(device, new Loose(temperature, false));
        }
    }

    private void breakOff(HeatNetwork from, Set<Long> piece, double temperature) {
        HeatNetwork network = new HeatNetwork();
        network.startBand(from.band());
        networks.add(network);
        for (long pos : piece) {
            from.removeConduit(pos);
            network.addConduit(pos, temperature);
            conduits.put(pos, network);
        }
        for (long device : List.copyOf(from.devices)) {
            if (touches(device, from)) continue;
            from.removeDevice(device);
            network.addDevice(device, temperature);
            devices.put(device, network);
        }
    }

    private List<Set<Long>> pieces(Set<Long> members) {
        List<Set<Long>> pieces = new ArrayList<>();
        Set<Long> left = new HashSet<>(members);
        while (!left.isEmpty()) {
            Set<Long> piece = new HashSet<>();
            ArrayDeque<Long> open = new ArrayDeque<>();
            long start = left.iterator().next();
            left.remove(start);
            open.add(start);
            while (!open.isEmpty()) {
                long pos = open.poll();
                piece.add(pos);
                for (long side : neighbors.of(pos)) {
                    if (left.remove(side)) open.add(side);
                }
            }
            pieces.add(piece);
        }
        return pieces;
    }

    private boolean touches(long device, HeatNetwork network) {
        for (long side : neighbors.of(device)) {
            if (conduits.get(side) == network) return true;
        }
        return false;
    }

    private boolean connect(long device, double temperature) {
        for (long side : neighbors.of(device)) {
            HeatNetwork network = conduits.get(side);
            if (network == null) continue;
            network.addDevice(device, temperature);
            devices.put(device, network);
            refresh(network);
            return true;
        }
        return false;
    }

    private void refresh(HeatNetwork network) {
        if (network.updateBand()) onBandChanged.accept(network);
    }
}
