package io.github.ycerdari.narra.domain;

import java.math.BigInteger;
import java.util.regex.Pattern;

public final class SmartCounter implements IdGenerator {
    private static final Pattern CODE = Pattern.compile("([a-zA-Z0-9]*?)([0-9]+)([a-zA-Z]*)");

    @Override public String next(String previous) {
        var parts = CODE.matcher(previous);
        if (!parts.matches()) throw new IllegalArgumentException("Set an alphanumeric seed containing a number.");
        String digits = parts.group(2);
        String value = new BigInteger(digits).add(BigInteger.ONE).toString();
        String code = parts.group(1) + "0".repeat(Math.max(0, digits.length() - value.length())) + value + parts.group(3);
        if (code.length() > 48) throw new IllegalArgumentException("Employee code limit reached. Review the counter.");
        return code;
    }
}
