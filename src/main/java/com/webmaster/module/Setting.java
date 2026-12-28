package com.webmaster.module;

public abstract class Setting {
    public final String id;
    public final String label;

    protected Setting(String id, String label) {
        this.id = id;
        this.label = label;
    }

    public static final class Toggle extends Setting {
        public boolean value;

        public Toggle(String id, String label, boolean value) {
            super(id, label);
            this.value = value;
        }
    }

    public static final class Slider extends Setting {
        public final double min;
        public final double max;
        public final double step;
        private double value;

        public Slider(String id, String label, double value, double min, double max, double step) {
            super(id, label);
            this.min = min;
            this.max = max;
            this.step = step;
            set(value);
        }

        public void set(double v) {
            double snapped = min + Math.round((v - min) / step) * step;
            value = Math.max(min, Math.min(max, snapped));
        }

        public double get() { return value; }

        public int asInt() { return (int) Math.round(value); }

        public double fraction() { return (value - min) / (max - min); }

        public String display() {
            return step >= 1 ? Integer.toString(asInt()) : String.format("%.2f", value);
        }
    }
}
