package org.potatodesigns.pyrofarmingutils.configuration;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

public final class ValidationReport {
    private final Set<String> errors = new LinkedHashSet<>();
    private final Set<String> warnings = new LinkedHashSet<>();

    public void error(String message) {
        errors.add(message);
    }

    public void warning(String message) {
        warnings.add(message);
    }

    public void addErrors(Iterable<String> messages) {
        messages.forEach(errors::add);
    }

    public void addWarnings(Iterable<String> messages) {
        messages.forEach(warnings::add);
    }

    public List<String> errors() {
        return List.copyOf(errors);
    }

    public List<String> warnings() {
        return List.copyOf(warnings);
    }

    public int warningCount() {
        return warnings.size();
    }

    public boolean hasErrors() {
        return !errors.isEmpty();
    }

    public boolean hasWarnings() {
        return !warnings.isEmpty();
    }

    public List<String> allProblems() {
        List<String> result = new ArrayList<>(errors);
        result.addAll(warnings);
        return List.copyOf(result);
    }
}