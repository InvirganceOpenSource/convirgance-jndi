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
import java.util.Hashtable;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import javax.naming.Binding;
import javax.naming.CompositeName;
import javax.naming.Context;
import javax.naming.Name;
import javax.naming.NameAlreadyBoundException;
import javax.naming.NameClassPair;
import javax.naming.NameNotFoundException;
import javax.naming.NameParser;
import javax.naming.NamingEnumeration;
import javax.naming.NamingException;
import javax.naming.Reference;
import javax.naming.Referenceable;
import javax.naming.spi.NamingManager;
import javax.naming.spi.ObjectFactory;
import javax.sql.DataSource;

/**
 * A lightweight, in-memory implementation of the JNDI {@link Context} interface.
 * A {@code Directory} maps JNDI names to objects and can be used anywhere a
 * {@code Context} is expected. Its primary use case is registering
 * {@link javax.sql.DataSource} instances under names like {@code jdbc/petclinic}
 * so they can be looked up from anywhere in an application, but any object can
 * be bound.
 *
 * <p>Names follow standard composite-name semantics: {@code jdbc/petclinic}
 * addresses an object inside a {@code jdbc} subcontext, and {@code bind} and
 * {@code rebind} automatically create missing intermediate subcontexts. Names
 * are case-sensitive.</p>
 *
 * <p>Standard JNDI object materialization is supported: binding a
 * {@link Referenceable} object stores its {@link Reference}, and {@code lookup}
 * resolves {@link Reference} and {@link ObjectFactory} bindings through
 * {@link NamingManager}, so bindings can be lazy. Use {@code lookupLink} to
 * retrieve the raw binding without materialization.</p>
 *
 * <p>A directory is purely in-memory: nothing is persisted, {@code close()} is
 * a no-op, and there are no referrals or remote contexts. Each directory is
 * thread-safe; operations that span multiple contexts (such as rename) are not
 * atomic.</p>
 *
 * @author jbanes
 */
public class Directory implements Context
{
    private static final NameParser DEFAULT_PARSER = new DefaultNameParser();

    private final Directory parent;
    private final String localName;
    private final Map<String, Object> bindings = new ConcurrentHashMap<>();
    private final Hashtable<Object, Object> environment;

    /**
     * Creates a new root directory.
     */
    public Directory()
    {
        this.parent = null;
        this.localName = "";
        this.environment = new Hashtable<>();
    }

    private Directory(Directory parent, String localName)
    {
        this.parent = parent;
        this.localName = localName;
        this.environment = new Hashtable<>(parent.environment);
    }

    @Override
    public Object lookup(Name name) throws NamingException
    {
        Directory context;
        String leaf;
        Object object;
        
        if(name == null) throw new NamingException("name cannot be null");
        if(name.isEmpty()) return this;

        context = resolveContext(name.getPrefix(name.size() - 1));
        leaf = name.get(name.size() - 1);
        object = context.bindings.get(leaf);
        
        if(object == null) throw new NameNotFoundException("Name not found: " + name);

        return materialize(object, leaf, name, context);
    }

    @Override
    public Object lookup(String name) throws NamingException
    {
        return lookup(parseName(name));
    }

    @Override
    public Object lookupLink(Name name) throws NamingException
    {
        Directory context;
        String leaf;
        Object object;
        
        if(name == null) throw new NamingException("name cannot be null");
        if(name.isEmpty()) return this;

        context = resolveContext(name.getPrefix(name.size() - 1));
        leaf = name.get(name.size() - 1);
        object = context.bindings.get(leaf);
        
        if(object == null) throw new NameNotFoundException("Name not found: " + name);

        return object;
    }

    @Override
    public Object lookupLink(String name) throws NamingException
    {
        return lookupLink(parseName(name));
    }

    @Override
    public void bind(Name name, Object object) throws NamingException
    {
        Directory context;
        String leaf;
        
        if(name == null) throw new NamingException("name cannot be null");
        if(object == null) throw new NamingException("object cannot be null");
        if(name.isEmpty()) throw new NamingException("cannot bind an empty name");

        object = toStoredObject(object, name);
        context = resolveOrCreateContext(name.getPrefix(name.size() - 1));
        leaf = name.get(name.size() - 1);

        if(context.bindings.putIfAbsent(leaf, object) != null) throw new NameAlreadyBoundException("Name already bound: " + leaf);
    }

    @Override
    public void bind(String name, Object object) throws NamingException
    {
        bind(parseName(name), object);
    }

    @Override
    public void rebind(Name name, Object object) throws NamingException
    {
        Directory context;
        String leaf;
        
        if(name == null) throw new NamingException("name cannot be null");
        if(object == null) throw new NamingException("object cannot be null");
        if(name.isEmpty()) throw new NamingException("cannot rebind an empty name");

        object = toStoredObject(object, name);
        context = resolveOrCreateContext(name.getPrefix(name.size() - 1));
        leaf = name.get(name.size() - 1);

        context.bindings.put(leaf, object);
    }

    @Override
    public void rebind(String name, Object object) throws NamingException
    {
        rebind(parseName(name), object);
    }

    @Override
    public void unbind(Name name) throws NamingException
    {
        Directory context;
        String leaf;
        
        if(name == null) throw new NamingException("name cannot be null");
        if(name.isEmpty()) throw new NamingException("cannot unbind an empty name");

        context = resolveContext(name.getPrefix(name.size() - 1));
        leaf = name.get(name.size() - 1);

        if(context.bindings.remove(leaf) == null) throw new NameNotFoundException("Name not found: " + name);
    }

    @Override
    public void unbind(String name) throws NamingException
    {
        unbind(parseName(name));
    }

    @Override
    public void rename(Name oldName, Name newName) throws NamingException
    {
        Directory oldContext;
        Directory newContext;
                
        String oldLeaf;
        String newLeaf;
        Object object;
        
        if(oldName == null) throw new NamingException("oldName cannot be null");
        if(newName == null) throw new NamingException("newName cannot be null");
        if(oldName.isEmpty() || newName.isEmpty()) throw new NamingException("cannot rename an empty name");

        oldContext = resolveContext(oldName.getPrefix(oldName.size() - 1));
        oldLeaf = oldName.get(oldName.size() - 1);
        object = oldContext.bindings.remove(oldLeaf);
        
        if(object == null) throw new NameNotFoundException("Name not found: " + oldName);

        newContext = resolveOrCreateContext(newName.getPrefix(newName.size() - 1));
        newLeaf = newName.get(newName.size() - 1);

        if(newContext.bindings.putIfAbsent(newLeaf, object) != null)
        {
            oldContext.bindings.put(oldLeaf, object);
            
            throw new NameAlreadyBoundException("Name already bound: " + newLeaf);
        }
    }

    @Override
    public void rename(String oldName, String newName) throws NamingException
    {
        rename(parseName(oldName), parseName(newName));
    }

    @Override
    public Context createSubcontext(Name name) throws NamingException
    {
        Directory context;
        String leaf;
        Directory created;
        
        if(name == null) throw new NamingException("name cannot be null");
        if(name.isEmpty()) throw new NamingException("cannot create a subcontext with an empty name");

        context = resolveOrCreateContext(name.getPrefix(name.size() - 1));
        leaf = name.get(name.size() - 1);
        created = new Directory(context, leaf);
        
        if(context.bindings.putIfAbsent(leaf, created) != null) throw new NameAlreadyBoundException("Name already bound: " + leaf);

        return created;
    }

    @Override
    public Context createSubcontext(String name) throws NamingException
    {
        return createSubcontext(parseName(name));
    }

    @Override
    public void destroySubcontext(Name name) throws NamingException
    {
        Directory context;
        String leaf;
        Object object;
        
        if(name == null) throw new NamingException("name cannot be null");
        if(name.isEmpty()) throw new NamingException("cannot destroy an empty name");

        context = resolveContext(name.getPrefix(name.size() - 1));
        leaf = name.get(name.size() - 1);
        object = context.bindings.get(leaf);
        
        if(object == null) throw new NameNotFoundException("Name not found: " + name);
        if(!(object instanceof Directory)) throw new NamingException("Not a subcontext: " + leaf);

        context.bindings.remove(leaf);
    }

    @Override
    public void destroySubcontext(String name) throws NamingException
    {
        destroySubcontext(parseName(name));
    }

    @Override
    public NamingEnumeration<NameClassPair> list(Name name) throws NamingException
    {
        Directory context = resolveContext(name);
        List<NameClassPair> list = new ArrayList<>();

        for(var entry : context.bindings.entrySet())
        {
            list.add(new NameClassPair(entry.getKey(), getClassName(entry.getValue())));
        }
        
        list.sort(Comparator.comparing(NameClassPair::getName));

        return toEnumeration(list);
    }

    @Override
    public NamingEnumeration<NameClassPair> list(String name) throws NamingException
    {
        return list(parseName(name));
    }

    @Override
    public NamingEnumeration<Binding> listBindings(Name name) throws NamingException
    {
        Directory context = resolveContext(name);
        List<Binding> list = new ArrayList<>();
        
        Object object;
        String className;

        for(var entry : context.bindings.entrySet())
        {
            object = entry.getValue();
            className = getClassName(object);
            
            list.add(new Binding(entry.getKey(), className, tryMaterialize(object, entry.getKey(), name, context)));
        }
        
        list.sort(Comparator.comparing(Binding::getName));

        return toEnumeration(list);
    }

    @Override
    public NamingEnumeration<Binding> listBindings(String name) throws NamingException
    {
        return listBindings(parseName(name));
    }

    @Override
    public NameParser getNameParser(Name name) throws NamingException
    {
        return DEFAULT_PARSER;
    }

    @Override
    public NameParser getNameParser(String name) throws NamingException
    {
        return DEFAULT_PARSER;
    }

    @Override
    public Name composeName(Name prefix, Name suffix) throws NamingException
    {
        CompositeName composed = new CompositeName();
        
        if(prefix == null) throw new NamingException("prefix cannot be null");
        if(suffix == null) throw new NamingException("suffix cannot be null");

        for(int i = 0; i < prefix.size(); i++) composed.add(prefix.get(i));
        for(int i = 0; i < suffix.size(); i++) composed.add(suffix.get(i));

        return composed;
    }

    @Override
    public String composeName(String prefix, String suffix) throws NamingException
    {
        return composeName(parseName(prefix), parseName(suffix)).toString();
    }

    @Override
    public Object addToEnvironment(String propName, Object propVal) throws NamingException
    {
        if(propName == null) throw new NamingException("propName cannot be null");
        if(propVal == null) return environment.remove(propName);

        return environment.put(propName, propVal);
    }

    @Override
    public Object removeFromEnvironment(String propName) throws NamingException
    {
        Object value;
        
        if(propName == null) throw new NamingException("propName cannot be null");

        value = environment.remove(propName);
        
        if(value == null) throw new NameNotFoundException("Environment name not found: " + propName);

        return value;
    }

    @Override
    public Hashtable<?, ?> getEnvironment() throws NamingException
    {
        return new Hashtable<>(environment);
    }

    @Override
    public void close() throws NamingException
    {
        // An in-memory directory holds no resources; closing is a no-op.
    }

    @Override
    public String getNameInNamespace() throws NamingException
    {
        return getPath();
    }

    /**
     * Returns the object bound to a name, cast to the expected type.
     *
     * @param name The name to look up
     * @param type The expected type of the bound object
     * @return The bound object
     * @throws NamingException if the name is not bound or the bound object is
     * not of the expected type
     */
    public <T> T lookup(String name, Class<T> type) throws NamingException
    {
        Object object = lookup(name);
        
        if(!type.isInstance(object)) throw new NamingException("Bound object is not a " + type.getName() + ": " + name);

        return type.cast(object);
    }

    /**
     * Binds a {@link DataSource} to a name. Convenience method for
     * {@link #bind(String, Object)}.
     *
     * @param name The name to bind
     * @param source The data source to bind
     * @throws NamingException if the binding fails
     */
    public void bindDataSource(String name, DataSource source) throws NamingException
    {
        bind(name, source);
    }

    /**
     * Returns the {@link DataSource} bound to a name. Convenience method for
     * {@link #lookup(String, Class)}.
     *
     * @param name The name to look up
     * @return The bound data source
     * @throws NamingException if the name is not bound or is not a data source
     */
    public DataSource lookupDataSource(String name) throws NamingException
    {
        return lookup(name, DataSource.class);
    }

    @Override
    public String toString()
    {
        String path = getPath();

        return path.isEmpty() ? "Directory[]" : "Directory[" + path + "]";
    }

    private static Name parseName(String name) throws NamingException
    {
        if(name == null) throw new NamingException("name cannot be null");

        return DEFAULT_PARSER.parse(name);
    }

    private static Object toStoredObject(Object object, Name name) throws NamingException
    {
        Reference reference;
        Referenceable referenceable;
        
        if(object instanceof Referenceable)
        {
            referenceable = (Referenceable)object;
            reference = referenceable.getReference();
            
            if(reference == null) throw new NamingException("Referenceable at " + name + " returned a null reference");

            return reference;
        }

        return object;
    }

    private Directory resolveContext(Name prefix) throws NamingException
    {
        Directory context = this;
        Object object;

        for(int i = 0; i < prefix.size(); i++)
        {
            object = context.bindings.get(prefix.get(i));

            if(object instanceof Directory) context = (Directory)object;
            else if(object == null) throw new NameNotFoundException("Name not found: " + prefix.get(i));
            else throw new NamingException("Not a context: " + prefix.get(i));
        }

        return context;
    }
    
    private Function<String, Directory> getDirectoryLambda(Directory current)
    {
        return key -> new Directory(current, key);
    }

    private Directory resolveOrCreateContext(Name prefix) throws NamingException
    {
        Directory context = this;
        Directory current;
        
        String component;
        Object object;

        for(int i = 0; i < prefix.size(); i++)
        {
            current = context;
            component = prefix.get(i);
            object = current.bindings.computeIfAbsent(component, getDirectoryLambda(current));
            
            if(object instanceof Directory) context = (Directory)object;
            else throw new NamingException("Not a context: " + component);
        }

        return context;
    }

    private Object materialize(Object object, String leaf, Name name, Directory context) throws NamingException
    {
        Object instance = null;
        Reference reference;
        ObjectFactory factory;
            
        if(object instanceof Reference)
        {
            try
            {
                reference = (Reference)object;
                instance = NamingManager.getObjectInstance(reference, name, context, getEnvironment());
            }
            catch(Exception e)
            {
                throw resolutionFailure("Reference at " + leaf + " could not be resolved", e);
            }

            if(instance == null) throw new NamingException("Reference at " + leaf + " could not be resolved by any object factory");

            return instance;
        }

        if(object instanceof ObjectFactory)
        {
            try
            {
                factory = (ObjectFactory)object;
                instance = factory.getObjectInstance(null, name, context, getEnvironment());
            }
            catch(Exception e)
            {
                throw resolutionFailure("Object factory at " + leaf + " failed", e);
            }

            if(instance == null) throw new NamingException("Object factory at " + leaf + " returned null");

            return instance;
        }

        return object;
    }

    private Object tryMaterialize(Object object, String leaf, Name name, Directory context)
    {
        try
        {
            return materialize(object, leaf, name, context);
        }
        catch(NamingException e)
        {
            return object;
        }
    }

    private static NamingException resolutionFailure(String message, Exception cause)
    {
        NamingException exception = new NamingException(message + ": " + cause.getMessage());
        
        exception.initCause(cause);

        return exception;
    }

    private static String getClassName(Object object)
    {
        if(object instanceof Reference) return ((Reference)object).getClassName();

        return object.getClass().getName();
    }

    private String getPath()
    {
        List<String> components = new ArrayList<>();
        Directory context = this;

        while(context.parent != null)
        {
            components.add(0, context.localName);
            context = context.parent;
        }

        return String.join("/", components);
    }

    private static <T> NamingEnumeration<T> toEnumeration(List<T> list)
    {
        return new NamingEnumeration<T>() {
            private final Iterator<T> iterator = list.iterator();

            @Override
            public T next() throws NamingException
            {
                if(!iterator.hasNext()) throw new NamingException("No more elements");
                return iterator.next();
            }

            @Override
            public T nextElement()
            {
                try
                {
                    return next();
                }
                catch(NamingException e)
                {
                    throw new NoSuchElementException(e.getMessage());
                }
            }

            @Override
            public boolean hasMore() throws NamingException
            {
                return iterator.hasNext();
            }

            @Override
            public boolean hasMoreElements()
            {
                try
                {
                    return hasMore();
                }
                catch(NamingException e)
                {
                    return false;
                }
            }

            @Override
            public void close() throws NamingException
            {
            }
        };
    }

    private static final class DefaultNameParser implements NameParser
    {
        @Override
        public Name parse(String name) throws NamingException
        {
            return new CompositeName(name);
        }
    }
}