package com.rogueion.emberworks.heat;

import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

/**
 * Conduits that touch each other, plus the machines and Fireboxes on them, all at one temperature.
 * Heat is counted once for the whole network, never per conduit. {@link HeatGrid} decides who belongs to it.
 */
public final class HeatNetwork {
    public static final double AMBIENT = 70;
    public static final double CONDUIT_CAPACITY = 1;
    public static final double DEVICE_CAPACITY = 5;
    /** Heat each conduit loses per tick, for every degree above {@link #AMBIENT}. */
    public static final double CONDUIT_LOSS = 0.0005;

    final Set<Long> conduits = new HashSet<>();
    final Set<Long> devices = new HashSet<>();

    /** Heat stored above {@link #AMBIENT}, in HU. */
    private double heat;
    private HeatBand band = HeatBand.COLD;

    HeatNetwork() {}

    public double temperature() {
        double capacity = capacity();
        return capacity == 0 ? AMBIENT : AMBIENT + heat / capacity;
    }

    public double heat() {
        return heat;
    }

    /** HU needed to warm the whole network by 1°F. */
    public double capacity() {
        return conduits.size() * CONDUIT_CAPACITY + devices.size() * DEVICE_CAPACITY;
    }

    public HeatBand band() {
        return band;
    }

    public Set<Long> conduits() {
        return Collections.unmodifiableSet(conduits);
    }

    public Set<Long> devices() {
        return Collections.unmodifiableSet(devices);
    }

    /** Adds up to {@code max} HU, but never past {@code target} °F. Returns what was added, so fuel burns to match. */
    public double heatTo(double target, double max) {
        double added = Math.clamp((target - temperature()) * capacity(), 0, max);
        heat += added;
        return added;
    }

    /** Takes out up to {@code wanted} HU, but never below {@code floor} °F. Returns what was taken. */
    public double coolTo(double floor, double wanted) {
        double taken = Math.clamp((temperature() - Math.max(floor, AMBIENT)) * capacity(), 0, wanted);
        heat -= taken;
        return taken;
    }

    /** Takes out up to {@code wanted} HU for a machine's work. Returns what it got. */
    public double draw(double wanted) {
        return coolTo(AMBIENT, wanted);
    }

    /** Loses heat to the air. Returns true if the network moved into another band. */
    boolean tick() {
        heat -= conduits.size() * CONDUIT_LOSS * (temperature() - AMBIENT);
        return updateBand();
    }

    boolean updateBand() {
        HeatBand next = band.update(temperature());
        if (next == band) return false;
        band = next;
        return true;
    }

    void startBand(HeatBand band) {
        this.band = band;
    }

    void addConduit(long pos, double temperature) {
        if (conduits.add(pos)) heat += (temperature - AMBIENT) * CONDUIT_CAPACITY;
    }

    void addDevice(long pos, double temperature) {
        if (devices.add(pos)) heat += (temperature - AMBIENT) * DEVICE_CAPACITY;
    }

    /** What leaves takes its share of the heat along, so the temperature stays the same. */
    void removeConduit(long pos) {
        double share = (temperature() - AMBIENT) * CONDUIT_CAPACITY;
        if (conduits.remove(pos)) settle(share);
    }

    void removeDevice(long pos) {
        double share = (temperature() - AMBIENT) * DEVICE_CAPACITY;
        if (devices.remove(pos)) settle(share);
    }

    private void settle(double share) {
        heat = conduits.isEmpty() && devices.isEmpty() ? 0 : heat - share;
    }

    void absorb(HeatNetwork other) {
        conduits.addAll(other.conduits);
        devices.addAll(other.devices);
        heat += other.heat;
        if (other.band.ordinal() > band.ordinal()) band = other.band;
    }
}
