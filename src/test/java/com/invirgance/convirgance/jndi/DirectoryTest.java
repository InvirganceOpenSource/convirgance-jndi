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
import java.util.List;
import javax.sql.DataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests for {@link Directory} binding, lookup, case-insensitivity, typed
 * lookups, listing, and integration with Convirgance (Core)'s DBMS.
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

    @Test
    public void testBindAndLookup()
    {
        TestDatabase database = new TestDatabase();
        directory.bind("jdbc/test", database);

        assertSame(database, directory.lookup("jdbc/test"));
        assertEquals(1, directory.size());
    }

    @Test
    public void testLookupIsCaseInsensitive()
    {
        Object object = new Object();
        directory.bind("jdbc/MyDatabase", object);

        assertSame(object, directory.lookup("JDBC/mydatabase"));
        assertSame(object, directory.lookup("  jdbc/MYDATABASE  "));
    }

    @Test
    public void testBindTwiceThrows()
    {
        directory.bind("jdbc/test", new Object());

        assertThrows(NameAlreadyBoundException.class, () -> directory.bind("JDBC/TEST", new Object()));
    }

    @Test
    public void testRebindReplaces()
    {
        Object first = new Object();
        Object second = new Object();
        directory.bind("jdbc/test", first);
        directory.rebind("jdbc/test", second);

        assertSame(second, directory.lookup("jdbc/test"));
        assertEquals(1, directory.size());
    }

    @Test
    public void testRebindBindsWhenAbsent()
    {
        Object object = new Object();
        directory.rebind("jdbc/test", object);

        assertSame(object, directory.lookup("jdbc/test"));
    }

    @Test
    public void testUnbindRemoves()
    {
        directory.bind("jdbc/test", new Object());
        directory.unbind("JDBC/TEST");

        assertFalse(directory.bound("jdbc/test"));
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
    public void testTypedLookup()
    {
        TestDatabase database = new TestDatabase();
        directory.bind("jdbc/test", database);

        assertSame(database, directory.lookup("jdbc/test", TestDatabase.class));
        assertThrows(NamingException.class, () -> directory.lookup("jdbc/test", String.class));
    }

    @Test
    public void testDataSourceConvenience()
    {
        TestDatabase database = new TestDatabase();
        directory.bindDataSource("jdbc/test", database);

        DataSource source = directory.lookupDataSource("jdbc/test");

        assertSame(database, source);
    }

    @Test
    public void testBound()
    {
        assertFalse(directory.bound("jdbc/test"));

        directory.bind("jdbc/test", new Object());

        assertTrue(directory.bound("JDBC/TEST"));
    }

    @Test
    public void testListIsSorted()
    {
        directory.bind("jdbc/charlie", new Object());
        directory.bind("jdbc/alpha", new Object());
        directory.bind("jdbc/bravo", new Object());

        List<Binding> bindings = directory.list();

        assertEquals(3, bindings.size());
        assertEquals("jdbc/alpha", bindings.get(0).getName());
        assertEquals("jdbc/bravo", bindings.get(1).getName());
        assertEquals("jdbc/charlie", bindings.get(2).getName());
    }

    @Test
    public void testBindingExposesObjectAndTime()
    {
        Object object = new Object();
        long before = System.currentTimeMillis();
        directory.bind("jdbc/test", object);
        long after = System.currentTimeMillis();

        Binding binding = directory.list().get(0);

        assertEquals("jdbc/test", binding.getName());
        assertSame(object, binding.getObject());
        assertTrue(binding.getBoundTime() >= before);
        assertTrue(binding.getBoundTime() <= after);
    }

    @Test
    public void testClear()
    {
        directory.bind("jdbc/test", new Object());
        directory.clear();

        assertEquals(0, directory.size());
        assertFalse(directory.bound("jdbc/test"));
    }

    @Test
    public void testNullNameThrows()
    {
        assertThrows(IllegalArgumentException.class, () -> directory.bind(null, new Object()));
        assertThrows(IllegalArgumentException.class, () -> directory.lookup("   "));
    }

    @Test
    public void testNullObjectThrows()
    {
        assertThrows(IllegalArgumentException.class, () -> directory.bind("jdbc/test", null));
    }

    @Test
    public void testDirectoriesAreIndependent()
    {
        Directory other = new Directory();
        directory.bind("jdbc/test", new Object());

        assertEquals(0, other.size());
        assertThrows(NameNotFoundException.class, () -> other.lookup("jdbc/test"));
    }

    @Test
    public void testDBMSIntegration()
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
        assertEquals(1, rows.get(0).get("id"));
        assertEquals("Alice", rows.get(0).get("name"));
        assertEquals(2, rows.get(1).get("id"));
        assertEquals("Bob", rows.get(1).get("name"));
    }
}