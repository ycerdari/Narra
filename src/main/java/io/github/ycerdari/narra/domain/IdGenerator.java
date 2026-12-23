package io.github.ycerdari.narra.domain;

@FunctionalInterface
public interface IdGenerator {
    String next(String previous);
}
