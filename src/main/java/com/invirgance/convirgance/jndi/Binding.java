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

/**
 * A single entry in a {@link Directory}: the name an object is bound to, the
 * object itself, and the time the binding was created. Bindings are immutable;
 * rebinding a name replaces the entry with a new {@code Binding} instance.
 *
 * @author jbanes
 */
public class Binding
{

    private final String name;
    private final Object object;
    private final long boundTime;

    /**
     * Creates a binding.
     *
     * @param name The name the object is bound to
     * @param object The bound object
     * @param boundTime The time (epoch milliseconds) the binding was created
     */
    public Binding(String name, Object object, long boundTime)
    {
        this.name = name;
        this.object = object;
        this.boundTime = boundTime;
    }

    /**
     * @return The name this object is bound to
     */
    public String getName()
    {
        return name;
    }

    /**
     * @return The bound object
     */
    public Object getObject()
    {
        return object;
    }

    /**
     * @return The time (epoch milliseconds) this binding was created
     */
    public long getBoundTime()
    {
        return boundTime;
    }

    @Override
    public String toString()
    {
        return name + " -> " + (object == null ? "null" : object.getClass().getName());
    }
}