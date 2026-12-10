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

import com.invirgance.convirgance.dbms.DBMS;
import com.invirgance.convirgance.dbms.Query;
import com.invirgance.convirgance.json.JSONObject;
import com.invirgance.convirgance.test.jdbc.TestDatabase;
import java.util.ArrayList;
import java.util.Hashtable;
import java.util.List;
import javax.naming.Binding;
import javax.naming.CompositeName;
import javax.naming.Context;
import javax.naming.InitialContext;
import javax.naming.Name;
import javax.naming.NameAlreadyBoundException;
import javax.naming.NameClassPair;
import javax.naming.NameNotFoundException;
import javax.naming.NamingEnumeration;
import javax.naming.NamingException;
import javax.naming.Reference;
import javax.naming.Referenceable;
import javax.naming.spi.ObjectFactory;
import javax.sql.DataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Tests for {@link Directory} as a JNDI {@link Context} implementation:
 * binding, lookup, composite names, subcontexts, materialization through
 * object factories and references, enumeration, renaming, environments,
 * {@link DirectoryFactory} bootstrapping, and integration with Convirgance
 * (Core)'s DBMS.
 *
 * @author jbanes
 */
public class DirectoryTest
{

    private Directory directory;

    @BeforeEach
    public void setUp()
    {
        directory = new Directory();
    }

    /**
     * An object factory used by the materialization tests. Produces a fixed string.
     */
    public static class TestObjectFactory implements ObjectFactory
    {

        @Override
        public Object getObjectInstance(Object object, Name name, Context nameCtx, Hashtable<?, ?> environment) throws Exception
        {
            return "materialized";
        }
    }

    /**
     * A referenceable object whose reference resolves through {@link TestObjectFactory}.
     */
    public static class TestReferenceable implements Referenceable
    {

        @Override
        public Reference getReference() throws NamingException
        {
            return new Reference("java.lang.String", TestObjectFactory.class.getName(), null);
        }
    }

    @Test
    public void testBindAndLookup() throws NamingException
    {
        TestDatabase database = new TestDatabase();
        directory.bind("petclinic", database);

        assertSame(database, directory.lookup("petclinic"));
    }

    @Test
    public void testCompoundName() throws NamingException
    {
        TestDatabase database = new TestDatabase();
        directory.bind("jdbc/petclinic", database);

        assertSame(database, directory.lookup("jdbc/petclinic"));
        assertSame(database, directory.lookup(new CompositeName("jdbc/petclinic")));
    }

    @Test
    public void testIntermediateSubcontextsAreCreated() throws NamingException
    {
        directory.bind("jdbc/petclinic", new TestDatabase());

        assertInstanceOf(Directory.class, directory.lookup("jdbc"));
    }

    @Test
    public void testNamesAreCaseSensitive() throws NamingException
    {
        Object object = new Object();
        directory.bind("jdbc/MyDatabase", object);

        assertSame(object, directory.lookup("jdbc/MyDatabase"));
        assertThrows(NameNotFoundException.class, () -> directory.lookup("JDBC/MYDATABASE"));
    }

    @Test
    public void testBindTwiceThrows() throws NamingException
    {
        directory.bind("jdbc/test", new Object());

        assertThrows(NameAlreadyBoundException.class, () -> directory.bind("jdbc/test", new Object()));
    }

    @Test
    public void testRebindReplaces() throws NamingException
    {
        Object first = new Object();
        Object second = new Object();
        directory.bind("jdbc/test", first);
        directory.rebind("jdbc/test", second);

        assertSame(second, directory.lookup("jdbc/test"));
    }

    @Test
    public void testRebindBindsWhenAbsent() throws NamingException
    {
        Object object = new Object();
        directory.rebind("jdbc/test", object);

        assertSame(object, directory.lookup("jdbc/test"));
    }

    @Test
    public void testUnbindRemoves() throws NamingException
    {
        directory.bind("jdbc/test", new Object());
        directory.unbind("jdbc/test");

        assertThrows(NameNotFoundException.class, () -> directory.lookup("jdbc/test"));
    }

    @Test
    public void testUnbindMissingThrows()
    {
        assertThrows(NameNotFoundException.class, () -> directory.unbind("jdbc/missing"));
    }

    @Test
    public void testLookupMissingThrows()
    {
        assertThrows(NameNotFoundException.class, () -> directory.lookup("jdbc/missing"));
    }

    @Test
    public void testLookupThroughLeafThrows() throws NamingException
    {
        directory.bind("jdbc/test", new Object());

        assertThrows(NamingException.class, () -> directory.lookup("jdbc/test/deeper"));
    }

    @Test
    public void testEmptyNames()
    {
        assertThrows(NamingException.class, () -> directory.bind("", new Object()));
    }

    @Test
    public void testEmptyNameLookupReturnsContext() throws NamingException
    {
        assertSame(directory, directory.lookup(""));
    }

    @Test
    public void testNullNameThrows()
    {
        assertThrows(NamingException.class, () -> directory.lookup((String) null));
        assertThrows(NamingException.class, () -> directory.bind((String) null, new Object()));
    }

    @Test
    public void testTypedLookup() throws NamingException
    {
        TestDatabase database = new TestDatabase();
        directory.bind("jdbc/test", database);

        assertSame(database, directory.lookup("jdbc/test", TestDatabase.class));
        assertThrows(NamingException.class, () -> directory.lookup("jdbc/test", String.class));
    }

    @Test
    public void testDataSourceConvenience() throws NamingException
    {
        TestDatabase database = new TestDatabase();
        directory.bindDataSource("jdbc/test", database);

        DataSource source = directory.lookupDataSource("jdbc/test");

        assertSame(database, source);
    }

    @Test
    public void testObjectFactoryInstance() throws NamingException
    {
        directory.bind("lazy", new TestObjectFactory());

        assertEquals("materialized", directory.lookup("lazy"));
        assertInstanceOf(TestObjectFactory.class, directory.lookupLink("lazy"));
    }

    @Test
    public void testReferenceableIsConvertedAndMaterialized() throws NamingException
    {
        directory.bind("lazy", new TestReferenceable());

        assertInstanceOf(Reference.class, directory.lookupLink("lazy"));
        assertEquals("materialized", directory.lookup("lazy"));
    }

    @Test
    public void testCreateAndDestroySubcontext() throws NamingException
    {
        Context jdbc = directory.createSubcontext("jdbc");
        jdbc.bind("test", new Object());

        assertNotNull(directory.lookup("jdbc"));
        assertNotNull(directory.lookup("jdbc/test"));

        directory.destroySubcontext("jdbc");

        assertThrows(NameNotFoundException.class, () -> directory.lookup("jdbc"));
    }

    @Test
    public void testCreateSubcontextTwiceThrows() throws NamingException
    {
        directory.createSubcontext("jdbc");

        assertThrows(NameAlreadyBoundException.class, () -> directory.createSubcontext("jdbc"));
    }

    @Test
    public void testDestroySubcontextOnLeafThrows() throws NamingException
    {
        directory.bind("jdbc/test", new Object());

        assertThrows(NamingException.class, () -> directory.destroySubcontext("jdbc/test"));
    }

    @Test
    public void testRenameSameParent() throws NamingException
    {
        Object object = new Object();
        directory.bind("jdbc/old", object);
        directory.rename("jdbc/old", "jdbc/new");

        assertSame(object, directory.lookup("jdbc/new"));
        assertThrows(NameNotFoundException.class, () -> directory.lookup("jdbc/old"));
    }

    @Test
    public void testRenameAcrossParents() throws NamingException
    {
        Object object = new Object();
        directory.bind("jdbc/old", object);
        directory.rename("jdbc/old", "other/new");

        assertSame(object, directory.lookup("other/new"));
        assertThrows(NameNotFoundException.class, () -> directory.lookup("jdbc/old"));
        assertInstanceOf(Directory.class, directory.lookup("jdbc"));
    }

    @Test
    public void testRenameToExistingThrows() throws NamingException
    {
        directory.bind("jdbc/first", new Object());
        directory.bind("jdbc/second", new Object());

        assertThrows(NameAlreadyBoundException.class, () -> directory.rename("jdbc/first", "jdbc/second"));

        assertNotNull(directory.lookup("jdbc/first"));
    }

    @Test
    public void testRenameMissingThrows()
    {
        assertThrows(NameNotFoundException.class, () -> directory.rename("jdbc/missing", "jdbc/new"));
    }

    @Test
    public void testListAndListBindings() throws NamingException
    {
        directory.bind("jdbc/alpha", new Object());
        directory.bind("jdbc/beta", new Object());
        directory.bind("root-level", new Object());

        List<String> listed = new ArrayList<>();
        NamingEnumeration<NameClassPair> pairs = directory.list("");
        while(pairs.hasMore()) listed.add(pairs.next().getName());

        List<String> bound = new ArrayList<>();
        NamingEnumeration<Binding> bindings = directory.listBindings("");
        while(bindings.hasMore()) bound.add(bindings.next().getName());

        List<String> jdbc = new ArrayList<>();
        NamingEnumeration<Binding> jdbcBindings = directory.listBindings("jdbc");
        while(jdbcBindings.hasMore()) jdbc.add(jdbcBindings.next().getName());

        assertEquals(List.of("jdbc", "root-level"), listed);
        assertEquals(List.of("jdbc", "root-level"), bound);
        assertEquals(List.of("alpha", "beta"), jdbc);
    }

    @Test
    public void testListMissingThrows()
    {
        assertThrows(NameNotFoundException.class, () -> directory.list("missing"));
    }

    @Test
    public void testEnvironment() throws NamingException
    {
        directory.addToEnvironment("test.key", "test.value");

        assertEquals("test.value", directory.getEnvironment().get("test.key"));
        assertEquals("test.value", directory.removeFromEnvironment("test.key"));
        assertThrows(NameNotFoundException.class, () -> directory.removeFromEnvironment("test.key"));
    }

    @Test
    public void testGetNameInNamespace() throws NamingException
    {
        assertEquals("", directory.getNameInNamespace());

        Context jdbc = directory.createSubcontext("jdbc");
        assertEquals("jdbc", jdbc.getNameInNamespace());

        Context petclinic = jdbc.createSubcontext("petclinic");
        assertEquals("jdbc/petclinic", petclinic.getNameInNamespace());
    }

    @Test
    public void testGetNameParserAndComposeName() throws NamingException
    {
        assertEquals("a/b", directory.composeName("a", "b"));
        assertEquals(2, directory.getNameParser("").parse("a/b").size());
    }

    @Test
    public void testDirectoryFactorySharesByProviderUrl() throws NamingException
    {
        DirectoryFactory factory = new DirectoryFactory();

        Hashtable<Object, Object> shared = new Hashtable<>();
        shared.put(Context.PROVIDER_URL, "memory:shared");
        Hashtable<Object, Object> sharedAgain = new Hashtable<>();
        sharedAgain.put(Context.PROVIDER_URL, "memory:shared");
        Hashtable<Object, Object> other = new Hashtable<>();
        other.put(Context.PROVIDER_URL, "memory:other");

        assertSame(factory.getInitialContext(shared), factory.getInitialContext(sharedAgain));
        assertNotSame(factory.getInitialContext(shared), factory.getInitialContext(other));
    }

    @Test
    public void testInitialContext() throws NamingException
    {
        Hashtable<String, String> environment = new Hashtable<>();
        environment.put(Context.INITIAL_CONTEXT_FACTORY, DirectoryFactory.class.getName());
        environment.put(Context.PROVIDER_URL, "memory:initial-context-test");

        TestDatabase database = new TestDatabase();

        InitialContext context = new InitialContext(environment);
        context.bind("jdbc/petclinic", database);
        context.close();

        InitialContext reopened = new InitialContext(environment);

        assertSame(database, reopened.lookup("jdbc/petclinic"));
        reopened.close();
    }

    @Test
    public void testDBMSIntegration() throws NamingException
    {
        TestDatabase database = new TestDatabase();
        database.register("select id, name from customers",
                TestDatabase.row("id", 1, "name", "Alice"),
                TestDatabase.row("id", 2, "name", "Bob"));

        directory.bindDataSource("jdbc/test", database);

        DBMS dbms = new DBMS(directory.lookupDataSource("jdbc/test"));
        List<JSONObject> rows = new ArrayList<>();

        for(JSONObject row : dbms.query(new Query("select id, name from customers"))) rows.add(row);

        assertEquals(2, rows.size());
        assertEquals("Alice", rows.get(0).get("name"));
        assertEquals("Bob", rows.get(1).get("name"));
    }

    @Test
    public void testDBMSLookup() throws NamingException
    {
        String initialFactory = System.getProperty(Context.INITIAL_CONTEXT_FACTORY);
        String providerUrl = System.getProperty(Context.PROVIDER_URL);

        try
        {
            TestDatabase database = new TestDatabase();
            database.register("select id, name from customers", TestDatabase.row("id", 1, "name", "Alice"));

            Hashtable<Object, Object> environment = new Hashtable<>();
            environment.put(Context.PROVIDER_URL, "memory:dbms-lookup");

            Context context = new DirectoryFactory().getInitialContext(environment);
            context.bind("jdbc/test", database);

            System.setProperty(Context.INITIAL_CONTEXT_FACTORY, DirectoryFactory.class.getName());
            System.setProperty(Context.PROVIDER_URL, "memory:dbms-lookup");

            DBMS dbms = DBMS.lookup("jdbc/test");
            assertNotNull(dbms);

            List<JSONObject> rows = new ArrayList<>();

            for(JSONObject row : dbms.query(new Query("select id, name from customers"))) rows.add(row);

            assertEquals(1, rows.size());
            assertEquals("Alice", rows.get(0).get("name"));
        }
        finally
        {
            if(initialFactory == null) System.clearProperty(Context.INITIAL_CONTEXT_FACTORY);
            else System.setProperty(Context.INITIAL_CONTEXT_FACTORY, initialFactory);

            if(providerUrl == null) System.clearProperty(Context.PROVIDER_URL);
            else System.setProperty(Context.PROVIDER_URL, providerUrl);
        }
    }
}