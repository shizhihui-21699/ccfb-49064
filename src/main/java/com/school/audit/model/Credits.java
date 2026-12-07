package com.school.audit.model;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Collection;
import java.util.Objects;

/**
 * 学分值对象。内部用 {@link BigDecimal} 精确表示（允许 0.5 学分等），
 * 求解补修凑法时再按一组学分的公共小数位缩放成整数单位做 DP。
 */
public final class Credits implements Comparable<Credits> {

    public static final Credits ZERO = new Credits(BigDecimal.ZERO);

    private final BigDecimal amount;

    private Credits(BigDecimal amount) {
        Objects.requireNonNull(amount, "credits");
        if (amount.signum() < 0) {
            throw new IllegalArgumentException("学分不能为负: " + amount);
        }
        this.amount = amount;
    }

    public static Credits of(BigDecimal amount) {
        return new Credits(amount);
    }

    public static Credits of(double value) {
        return new Credits(BigDecimal.valueOf(value));
    }

    public static Credits of(String value) {
        return new Credits(new BigDecimal(value));
    }

    public BigDecimal amount() {
        return amount;
    }

    public Credits add(Credits other) {
        return new Credits(amount.add(other.amount));
    }

    /** 返回 {@code this - other}；若结果为负抛出异常（调用方应先比较）。 */
    public Credits subtract(Credits other) {
        BigDecimal result = amount.subtract(other.amount);
        if (result.signum() < 0) {
            throw new IllegalArgumentException("学分相减为负: " + amount + " - " + other.amount);
        }
        return new Credits(result);
    }

    public Credits max(Credits other) {
        return compareTo(other) >= 0 ? this : other;
    }

    public boolean isZero() {
        return amount.signum() == 0;
    }

    public boolean atLeast(Credits other) {
        return compareTo(other) >= 0;
    }

    @Override
    public int compareTo(Credits other) {
        return amount.compareTo(other.amount);
    }

    /**
     * 一组学分值共同的小数位数，保证缩放后全部为整数。
     * 例如 1.5 / 2.0 / 3.25 → scale=2。
     */
    public static int commonScale(Collection<Credits> values) {
        int scale = 0;
        for (Credits c : values) {
            int s = c.amount.stripTrailingZeros().scale();
            if (s > scale) {
                scale = s;
            }
        }
        return Math.max(scale, 0);
    }

    /** 按 {@code scale} 缩放为整数单位，例如 1.5 在 scale=2 下为 150。 */
    public long toUnits(int scale) {
        return amount.movePointRight(scale).setScale(0, RoundingMode.UNNECESSARY).longValueExact();
    }

    public static Credits fromUnits(long units, int scale) {
        return new Credits(BigDecimal.valueOf(units).movePointLeft(scale));
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof Credits other)) {
            return false;
        }
        return amount.compareTo(other.amount) == 0;
    }

    @Override
    public int hashCode() {
        return amount.stripTrailingZeros().hashCode();
    }

    @Override
    public String toString() {
        return amount.stripTrailingZeros().toPlainString();
    }
}
