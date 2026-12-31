package com.rogueion.emberworks.heat;

/** What a player reads on screen. Everything is stored and calculated in °F. */
public enum TemperatureUnit {
    FAHRENHEIT("°F"),
    CELSIUS("°C");

    private final String symbol;

    TemperatureUnit(String symbol) {
        this.symbol = symbol;
    }

    public double fromFahrenheit(double fahrenheit) {
        return this == CELSIUS ? (fahrenheit - 32) * 5 / 9 : fahrenheit;
    }

    public double toFahrenheit(double degrees) {
        return this == CELSIUS ? degrees * 9 / 5 + 32 : degrees;
    }

    /** For example "1,500°F" or "816°C". */
    public String format(double fahrenheit) {
        return String.format(java.util.Locale.ROOT, "%,d%s", Math.round(fromFahrenheit(fahrenheit)), symbol);
    }
}
