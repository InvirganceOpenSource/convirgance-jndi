/*
 * The MIT License
 *
 * Copyright 2026 INVIRGANCE LLC.
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be included in
 * all copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
 * LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
 * OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN
 * THE SOFTWARE.
 */
package com.invirgance.convirgance.jndi;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import javax.sql.DataSource;

/**
 * A lightweight, in-memory naming directory inspired by JNDI. A {@code Directory}
 * maps simple, case-insensitive names to objects. Its primary use case is
 * registering {@link javax.sql.DataSource} instances by name so they can be
 * looked up from anywhere in an application, but any object can be bound.
 *
 * <p>Unlike a full JNDI implementation, a directory is purely in-memory, does
 * not depend on {@code javax.naming}, and does not support subcontexts,
 * referrals, or remote naming services. Directory instances are thread-safe
 * and may be shared across threads.</p>
 *
 * @author jbanes
 */
public class Directory
{

    private final Map<String, Binding> bindings = new ConcurrentHashMap<>();

    /**
     * Binds an object to a name. The name must not already be bound.
     *
     * @param name The name to bind (case-insensitive; leading and trailing
     * whitespace is ignored)
     * @param object The object to bind
     * @throws IllegalArgumentException if the name is null, blank, or if the
     * object is null
     * @throws NameAlreadyBoundException if the name is already bound
     */
    public void bind(String name, Object object)
    {
        if(object == null) throw new IllegalArgumentException("object cannot be null");

        String key = normalizeName(name);
        Binding binding = new Binding(name.trim(), object, System.currentTimeMillis());

        if(bindings.putIfAbsent(key, binding) != null) throw new NameAlreadyBoundException("Name already bound: " + name.trim());
    }

    /**
     * Binds a {@link DataSource} to a name. Convenience method for
     * {@link #bind(String, Object)}.
     *
     * @param name The name to bind
     * @param source The data source to bind
     */
    public void bindDataSource(String name, DataSource source)
    {
        bind(name, source);
    }

    /**
     * Binds an object to a name, replacing any existing binding.
     *
     * @param name The name to bind
     * @param object The object to bind
     * @throws IllegalArgumentException if the name is null, blank, or if the
     * object is null
     */
    public void rebind(String name, Object object)
    {
        if(object == null) throw new IllegalArgumentException("object cannot be null");

        String key = normalizeName(name);
        bindings.put(key, new Binding(name.trim(), object, System.currentTimeMillis()));
    }

    /**
     * Removes the binding for a name.
     *
     * @param name The name to unbind
     * @throws IllegalArgumentException if the name is null or blank
     * @throws NameNotFoundException if the name is not bound
     */
    public void unbind(String name)
    {
        if(bindings.remove(normalizeName(name)) == null) throw new NameNotFoundException("Name not found: " + name.trim());
    }

    /**
     * Returns the object bound to a name.
     *
     * @param name The name to look up
     * @return The bound object
     * @throws IllegalArgumentException if the name is null or blank
     * @throws NameNotFoundException if the name is not bound
     */
    public Object lookup(String name)
    {
        Binding binding = bindings.get(normalizeName(name));
        if(binding == null) throw new NameNotFoundException("Name not found: " + name.trim());

        return binding.getObject();
    }

    /**
     * Returns the object bound to a name, cast to the expected type.
     *
     * @param name The name to look up
     * @param type The expected type of the bound object
     * @return The bound object
     * @throws IllegalArgumentException if the name is null or blank
     * @throws NameNotFoundException if the name is not bound
     * @throws NamingException if the bound object is not of the expected type
     */
    public <T> T lookup(String name, Class<T> type)
    {
        Object object = lookup(name);
        if(!type.isInstance(object)) throw new NamingException("Bound object is not a " + type.getName() + ": " + name.trim());

        return type.cast(object);
    }

    /**
     * Returns the {@link DataSource} bound to a name. Convenience method for
     * {@link #lookup(String, Class)}.
     *
     * @param name The name to look up
     * @return The bound data source
     */
    public DataSource lookupDataSource(String name)
    {
        return lookup(name, DataSource.class);
    }

    /**
     * Checks whether a name is bound.
     *
     * @param name The name to check
     * @return {@code true} if the name is bound, otherwise {@code false}
     * @throws IllegalArgumentException if the name is null or blank
     */
    public boolean bound(String name)
    {
        return bindings.containsKey(normalizeName(name));
    }

    /**
     * Returns all bindings in this directory, sorted by name. The returned list
     * is a snapshot; later changes to this directory are not reflected in it.
     *
     * @return The bindings in this directory
     */
    public List<Binding> list()
    {
        List<Binding> list = new ArrayList<>(bindings.values());
        list.sort(Comparator.comparing(Binding::getName, String.CASE_INSENSITIVE_ORDER));

        return list;
    }

    /**
     * @return The number of bindings in this directory
     */
    public int size()
    {
        return bindings.size();
    }

    /**
     * Removes all bindings from this directory.
     */
    public void clear()
    {
        bindings.clear();
    }

    private String normalizeName(String name)
    {
        if(name == null) throw new IllegalArgumentException("name cannot be null");

        String trimmed = name.trim();
        if(trimmed.isEmpty()) throw new IllegalArgumentException("name cannot be empty");

        return trimmed.toLowerCase(Locale.ROOT);
    }
}