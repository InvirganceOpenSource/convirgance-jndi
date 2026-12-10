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

import java.util.Hashtable;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import javax.naming.Context;
import javax.naming.NamingException;
import javax.naming.spi.InitialContextFactory;

/**
 * An {@link InitialContextFactory} that creates {@link Directory} instances,
 * making the in-memory directory usable as a standard JNDI provider:
 *
 * <pre>
 * Hashtable&lt;String, String&gt; environment = new Hashtable&lt;&gt;();
 * environment.put(Context.INITIAL_CONTEXT_FACTORY, "com.invirgance.convirgance.jndi.DirectoryFactory");
 * environment.put(Context.PROVIDER_URL, "memory:");
 *
 * Context context = new InitialContext(environment);
 * context.bind("jdbc/petclinic", dataSource);
 * </pre>
 *
 * <p>Each distinct {@code PROVIDER_URL} maps to a single shared root
 * {@link Directory}, so bindings made through one {@code InitialContext} are
 * visible to any other context created with the same URL. The provider URL is
 * otherwise treated as an opaque key; no scheme parsing is performed.</p>
 *
 * @author jbanes
 */
public class DirectoryFactory implements InitialContextFactory
{

    private static final Map<String, Directory> directories = new ConcurrentHashMap<>();

    @Override
    public Context getInitialContext(Hashtable<?, ?> environment) throws NamingException
    {
        Object url = environment == null ? null : environment.get(Context.PROVIDER_URL);
        String key = url == null ? "" : url.toString().trim();

        return directories.computeIfAbsent(key, name -> new Directory());
    }
}