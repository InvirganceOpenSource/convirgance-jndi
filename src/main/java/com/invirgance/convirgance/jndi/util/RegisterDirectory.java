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
package com.invirgance.convirgance.jndi.util;

import com.invirgance.convirgance.jndi.DirectoryFactory;
import javax.naming.Context;
import javax.naming.InitialContext;
import javax.naming.NameAlreadyBoundException;
import javax.naming.NameNotFoundException;
import javax.naming.NamingException;
import javax.naming.NoInitialContextException;
import javax.sql.DataSource;

/**
 * Static helpers for registering and looking up {@link DataSource} bindings
 * in the current JNDI environment.
 *
 * <p>{@link #register(String, DataSource)} uses whatever JNDI the JVM
 * currently resolves - an application server's environment, or a provider
 * configured through system properties. If no JNDI provider is available, it
 * bootstraps Convirgance (JNDI)'s in-memory directory by setting the
 * {@code java.naming.factory.initial} system property to
 * {@link DirectoryFactory} (and {@code java.naming.provider.url} to
 * {@code memory:} if not already set), then retries against it.</p>
 *
 * <p>{@link #lookupDataSource(String)} only reads from the current JNDI; it
 * never bootstraps. It returns {@code null} when no JNDI provider is
 * available or when the name is not bound.</p>
 *
 * @author jbanes
 */
public class RegisterDirectory
{

    private static final String IN_MEMORY_PROVIDER_URL = "memory:";

    private RegisterDirectory()
    {
        // Static utility; do not instantiate.
    }

    /**
     * Registers a {@link DataSource} under a name in the current JNDI
     * environment. If no JNDI provider is available, the in-memory directory
     * is bootstrapped through system properties and the registration is
     * retried against it.
     *
     * <p>The name must not already be bound; binding checks use
     * {@code lookupLink}, so an existing binding is never materialized.</p>
     *
     * @param name The name to register the data source under
     * @param source The data source to register
     * @throws NameAlreadyBoundException if the name is already bound
     * @throws NamingException if the JNDI operation fails
     */
    public static void register(String name, DataSource source) throws NamingException
    {
        Context context = new InitialContext();
        boolean bound;

        try
        {
            bound = isBound(context, name);
        }
        catch(NoInitialContextException e)
        {
            initializeInMemoryDirectory();
            context = new InitialContext();
            bound = isBound(context, name);
        }

        if(bound) throw new NameAlreadyBoundException("Name already bound: " + name);

        context.bind(name, source);
    }

    /**
     * Returns the {@link DataSource} bound to a name in the current JNDI
     * environment, or {@code null} if there is none.
     *
     * <p>This method never bootstraps a directory: it returns {@code null}
     * when no JNDI provider is available or when the name is not bound. If
     * the binding exists but is not a {@link DataSource}, a
     * {@code ClassCastException} is thrown.</p>
     *
     * @param name The name to look up
     * @return The bound data source, or {@code null} if JNDI is unavailable
     * or the name is not bound
     * @throws NamingException if the lookup fails for any other reason
     */
    public static DataSource lookupDataSource(String name) throws NamingException
    {
        Context context = new InitialContext();

        try
        {
            return (DataSource) context.lookup(name);
        }
        catch(NameNotFoundException | NoInitialContextException e)
        {
            return null;
        }
    }

    private static boolean isBound(Context context, String name) throws NamingException
    {
        try
        {
            context.lookupLink(name);
            return true;
        }
        catch(NameNotFoundException e)
        {
            return false;
        }
    }

    private static void initializeInMemoryDirectory()
    {
        if(System.getProperty(Context.INITIAL_CONTEXT_FACTORY) == null) System.setProperty(Context.INITIAL_CONTEXT_FACTORY, DirectoryFactory.class.getName());
        if(System.getProperty(Context.PROVIDER_URL) == null) System.setProperty(Context.PROVIDER_URL, IN_MEMORY_PROVIDER_URL);
    }
}