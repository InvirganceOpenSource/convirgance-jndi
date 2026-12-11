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
import com.invirgance.convirgance.test.jdbc.TestDatabase;
import java.util.Hashtable;
import javax.naming.Context;
import javax.naming.NameAlreadyBoundException;
import javax.naming.NamingException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Tests for {@link RegisterDirectory}: in-memory bootstrapping when no JNDI
 * is available, reuse of an existing JNDI environment, already-bound
 * failures, and null-returning lookups. System properties are snapshotted
 * before each test and restored afterward.
 *
 * @author jbanes
 */
public class RegisterDirectoryTest
{

    private String initialFactory;
    private String providerUrl;

    @BeforeEach
    public void snapshotProperties()
    {
        initialFactory = System.getProperty(Context.INITIAL_CONTEXT_FACTORY);
        providerUrl = System.getProperty(Context.PROVIDER_URL);
    }

    @AfterEach
    public void restoreProperties()
    {
        if(initialFactory == null) System.clearProperty(Context.INITIAL_CONTEXT_FACTORY);
        else System.setProperty(Context.INITIAL_CONTEXT_FACTORY, initialFactory);

        if(providerUrl == null) System.clearProperty(Context.PROVIDER_URL);
        else System.setProperty(Context.PROVIDER_URL, providerUrl);
    }

    @Test
    public void testRegisterBootstrapsInMemoryDirectory() throws NamingException
    {
        System.clearProperty(Context.INITIAL_CONTEXT_FACTORY);
        System.clearProperty(Context.PROVIDER_URL);

        TestDatabase database = new TestDatabase();
        RegisterDirectory.register("jdbc/test", database);

        assertEquals(DirectoryFactory.class.getName(), System.getProperty(Context.INITIAL_CONTEXT_FACTORY));
        assertEquals("memory:", System.getProperty(Context.PROVIDER_URL));
        assertSame(database, RegisterDirectory.lookupDataSource("jdbc/test"));
    }

    @Test
    public void testRegisterTwiceThrows() throws NamingException
    {
        System.clearProperty(Context.INITIAL_CONTEXT_FACTORY);
        System.clearProperty(Context.PROVIDER_URL);

        RegisterDirectory.register("jdbc/duplicate", new TestDatabase());

        assertThrows(NameAlreadyBoundException.class, () -> RegisterDirectory.register("jdbc/duplicate", new TestDatabase()));
    }

    @Test
    public void testLookupWithoutJndiReturnsNull() throws NamingException
    {
        System.clearProperty(Context.INITIAL_CONTEXT_FACTORY);
        System.clearProperty(Context.PROVIDER_URL);

        assertNull(RegisterDirectory.lookupDataSource("jdbc/anything"));
        assertNull(System.getProperty(Context.INITIAL_CONTEXT_FACTORY));
    }

    @Test
    public void testLookupMissingBindingReturnsNull() throws NamingException
    {
        System.setProperty(Context.INITIAL_CONTEXT_FACTORY, DirectoryFactory.class.getName());
        System.setProperty(Context.PROVIDER_URL, "memory:register-missing");

        assertNull(RegisterDirectory.lookupDataSource("jdbc/missing"));
    }

    @Test
    public void testRegisterUsesExistingJndi() throws NamingException
    {
        System.setProperty(Context.INITIAL_CONTEXT_FACTORY, DirectoryFactory.class.getName());
        System.setProperty(Context.PROVIDER_URL, "memory:register-existing");

        TestDatabase database = new TestDatabase();
        RegisterDirectory.register("jdbc/test", database);

        assertEquals("memory:register-existing", System.getProperty(Context.PROVIDER_URL));

        Hashtable<Object, Object> environment = new Hashtable<>();
        environment.put(Context.PROVIDER_URL, "memory:register-existing");

        Context context = new DirectoryFactory().getInitialContext(environment);

        assertSame(database, context.lookup("jdbc/test"));
        assertThrows(NameAlreadyBoundException.class, () -> RegisterDirectory.register("jdbc/test", new TestDatabase()));
    }
}