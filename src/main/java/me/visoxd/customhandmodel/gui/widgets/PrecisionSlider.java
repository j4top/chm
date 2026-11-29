package me.visoxd.customhandmodel.gui.widgets;

import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.network.chat.Component;

import java.util.Locale;
import java.util.function.Consumer;

public class PrecisionSlider extends AbstractSliderButton {
    private final String prefix;
    private final double min;
    private final double max;
    private final double step;
    private final boolean isInteger;
    private final Consumer<Double> onValueChange;

    public PrecisionSlider(int x, int y, int width, int height, String prefix, double min, double max, double current, double step, boolean isInteger, Consumer<Double> onValueChange) {
        super(x, y, width, height, Component.empty(), toNormalized(current, min, max));
        this.prefix = prefix;
        this.min = min;
        this.max = max;
        this.step = step;
        this.isInteger = isInteger;
        this.onValueChange = onValueChange;
        updateMessage();
    }

    private static double toNormalized(double value, double min, double max) {
        return Math.max(0.0, Math.min(1.0, (value - min) / (max - min)));
    }

    private double getActualValue() {
        double val = min + this.value * (max - min);
        if (step > 0.0) {
            val = Math.round(val / step) * step;
        }
        return Math.max(min, Math.min(max, val));
    }

    @Override
    protected void updateMessage() {
        double actual = getActualValue();
        if (isInteger) {
            setMessage(Component.literal(prefix + ": " + Math.round(actual)));
        } else {
            setMessage(Component.literal(String.format(Locale.US, "%s: %.2f", prefix, actual)));
        }
    }

    @Override
    protected void applyValue() {
        double actual = getActualValue();
        if (onValueChange != null) {
            onValueChange.accept(actual);
        }
    }
}
