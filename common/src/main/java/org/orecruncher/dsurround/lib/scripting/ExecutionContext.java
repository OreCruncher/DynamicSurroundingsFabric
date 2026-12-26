// SPDX-License-Identifier: MIT
// Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

package org.orecruncher.dsurround.lib.scripting;

import com.google.common.base.Preconditions;
import org.orecruncher.dsurround.lib.logging.IModLog;
import org.orecruncher.dsurround.lib.logging.LogThrottle;
import org.orecruncher.dsurround.lib.scripting.engine.expression.Expression;
import org.orecruncher.dsurround.lib.scripting.engine.ScriptEngine;
import org.orecruncher.dsurround.lib.scripting.engine.ScriptException;
import org.orecruncher.dsurround.lib.scripting.engine.ScriptHelpers;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

/**
 * Holds a script engine along with its variable sets, and evaluates scripts against it.
 * <p>
 * Configuration ({@link #add(VariableSet)} and {@link #configureScripting(IConfigureScripting)}) is expected to
 * happen from a single thread during setup. Evaluation is safe from multiple threads as far as the engine is
 * concerned; whether it is safe overall depends on the variable sets being thread-safe.
 */
public final class ExecutionContext {

    private final IModLog logger;
    private final String contextName;
    private final ScriptEngine engine;
    private final List<VariableSet> variables = new ArrayList<>(8);
    private final Set<String> variableSetNames = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);

    // What was compiled with the current definitions, replaced whole when they change (see Compiled)
    private volatile Compiled compiled = new Compiled(0);
    // Runtime errors, keyed by script text, so a broken script run every tick logs only once (per definition change)
    private final LogThrottle<String> scriptFailures;

    public ExecutionContext(final String contextName, IModLog logger) {
        this.logger = logger;
        this.contextName = contextName;
        this.scriptFailures = LogThrottle.oncePerKey(logger, "script errors", "the script definitions change");
        this.engine = new ScriptEngine();
        this.logger.info("[%s] Configured", this.contextName);
    }

    public void add(final VariableSet varSet) {
        Preconditions.checkNotNull(varSet);
        if (this.variableSetNames.contains(varSet.getSetName()))
            throw new IllegalStateException(String.format("Variable set '%s' already defined!", varSet.getSetName()));

        this.configureScripting(varSet);
        this.variableSetNames.add(varSet.getSetName());
        this.variables.add(varSet);
    }

    public void configureScripting(IConfigureScripting config) {
        config.configure(this.engine);
        this.onDefinitionsChanged();
    }

    /**
     * Defines the config files' constants and one section's functions, in place of what was defined before; scripts
     * compile again with them. Each problem is described to {@code problems}, and what it concerns is left out.
     */
    public void define(ScriptDefinitions definitions, ScriptDefinitions.Section functions, Consumer<String> problems) {
        Preconditions.checkNotNull(definitions);
        definitions.defineIn(this.engine, functions, problems);
        // Compiled scripts hold the definitions they were compiled with: new caches, after the definitions are in
        this.onDefinitionsChanged();
    }

    public String getName() {
        return this.contextName;
    }

    public void tick() {
        this.variables.forEach(VariableSet::tick);
    }

    /**
     * Evaluates the script as a condition. A script that fails, returns null, or returns a value that cannot be
     * converted to a boolean is treated as false (and the problem is logged once).
     * <p>
     * This is the common call, so it evaluates directly to a boolean rather than going through
     * {@link #eval(Script)} and its Optional.
     */
    public boolean check(final Script script) {
        Preconditions.checkNotNull(script);
        Object value;
        try {
            value = this.getExpression(script, this.compiled).eval();
        } catch (final ScriptException e) {
            this.reportScriptError(script, e);
            return false;
        } catch (final Throwable t) {
            this.reportUnexpectedError(script, t);
            return false;
        }

        if (value instanceof Boolean b)
            return b;
        var converted = ScriptHelpers.tryToBoolean(value);
        if (converted != null)
            return converted;
        // The exception is only created if the message is logged, so a script failing every tick costs nothing extra
        this.scriptFailures.error(script.asString(), () -> conversionError(value),
                "Script result cannot be converted to a boolean: %s", script.asString());
        return false;
    }

    /**
     * The exception explaining why {@code value} isn't a boolean, for the log.
     */
    private static Throwable conversionError(final Object value) {
        try {
            ScriptHelpers.toBoolean(value);
        } catch (final ScriptException e) {
            return e;
        }
        return new IllegalArgumentException("Cannot convert to a boolean: " + value);
    }

    public Optional<Object> eval(final Script script) {
        Preconditions.checkNotNull(script);
        try {
            var func = this.getExpression(script, this.compiled);
            return Optional.ofNullable(func.eval());
        } catch (final ScriptException e) {
            this.reportScriptError(script, e);
            return Optional.of(e.getMessage());
        } catch (final Throwable t) {
            this.reportUnexpectedError(script, t);
            return Optional.of("ERROR? " + t.getMessage());
        }
    }

    private void reportScriptError(final Script script, final ScriptException e) {
        this.scriptFailures.error(script.asString(), e, () -> e.getMessageForLogging(script.asString()));
    }

    private void reportUnexpectedError(final Script script, final Throwable t) {
        this.scriptFailures.error(script.asString(), t, "Error executing script: %s", script.asString());
    }

    private void onDefinitionsChanged() {
        // After the engine has the new definitions: a compile that takes these caches sees them
        this.compiled = new Compiled(this.compiled.generation + 1);
        this.scriptFailures.reset();
    }

    private Expression getExpression(final Script script, final Compiled compiled) {
        var cached = script.getCompiledExpression(this, compiled.generation);
        if (cached != null)
            return cached;
        var expression = this.generateExpression(script.asString(), compiled);
        script.setCompiledScript(this, compiled.generation, expression);
        return expression;
    }

    private Expression generateExpression(final String script, final Compiled compiled) {
        var cached = compiled.expressions.get(script);
        if (cached != null)
            return cached;
        cached = compiled.failed.get(script);
        if (cached != null)
            return cached;

        try {
            var expression = this.engine.compile(script);
            compiled.expressions.put(script, expression);
            return expression;
        } catch (final ScriptException e) {
            var msg = e.getMessageForLogging(script);
            this.logger.error(e, "%s", msg);
            var error = e.asExpression();
            compiled.failed.put(script, error);
            return error;
        } catch (final Throwable t) {
            this.logger.error(t, "Error compiling script: %s", t.getMessage());
            var error = makeErrorFunction(t);
            compiled.failed.put(script, error);
            return error;
        }
    }

    /**
     * The scripts compiled with one set of definitions, and those that failed with them. A change of definitions puts
     * new ones in place, in one write, once the engine has them; a compile works with the ones it took as it began and
     * keeps its result there. One begun before a change (with the old definitions, or a mix if the change came
     * partway) so leaves its result in caches no longer used. Clearing shared caches instead, a compile that had
     * checked the definitions were current could still store an old result after the clearing, kept from then on.
     */
    private static final class Compiled {
        // Moved on each change, for the compiled expression each Script keeps
        final int generation;
        // Successfully compiled scripts, keyed by script text
        final Map<String, Expression> expressions = new ConcurrentHashMap<>(32);
        // Scripts that failed to compile, keyed by script text
        final Map<String, Expression> failed = new ConcurrentHashMap<>();

        Compiled(final int generation) {
            this.generation = generation;
        }
    }

    private static Expression makeErrorFunction(Throwable t) {
        var msg = String.valueOf(t.getMessage());
        return () -> msg;
    }
}
