# Convirgance (JNDI)

![Version](https://img.shields.io/badge/Version-pre&dash;release-blue) ![License](https://img.shields.io/badge/License-MIT-green) ![Repository](https://img.shields.io/badge/Platform-Java-gold)

A lightweight, in-memory implementation of the JNDI `javax.naming.Context` interface. Register objects - primarily `javax.sql.DataSource` instances - under standard JNDI names, then look them up from anywhere in your application. No application server required: the real `Context` API, standard `javax.naming` exceptions, and standard name semantics, running entirely in memory.

## Installation

Add the following dependency to your project:

```xml
<dependency>
    <groupId>com.invirgance</groupId>
    <artifactId>convirgance-jndi</artifactId>
    <version>0.1.0-SNAPSHOT</version>
</dependency>
```

## Usage

### As a Context

The primary use case is registering data sources by name:

```java
Directory directory = new Directory();
directory.bind("jdbc/petclinic", dataSource);

DataSource source = directory.lookupDataSource("jdbc/petclinic");
DBMS dbms = new DBMS(source);

Iterable<JSONObject> results = dbms.query(new Query("select id, name from customers"));
```

### As a JNDI provider

`DirectoryFactory` is an `InitialContextFactory`, so the directory can also be used as a standard JNDI provider:

```java
Hashtable<String, String> environment = new Hashtable<>();
environment.put(Context.INITIAL_CONTEXT_FACTORY, "com.invirgance.convirgance.jndi.DirectoryFactory");
environment.put(Context.PROVIDER_URL, "memory:");

Context context = new InitialContext(environment);
context.bind("jdbc/petclinic", dataSource);

DataSource source = (DataSource) context.lookup("jdbc/petclinic");
```

Each distinct `PROVIDER_URL` maps to a single shared root directory, so bindings made through one `InitialContext` are visible to any other context created with the same URL.

### With Convirgance (Core)'s DBMS.lookup

`DBMS.lookup` creates a standard no-arg `InitialContext`, so it can be pointed at the directory with JVM system properties:

```
-Djava.naming.factory.initial=com.invirgance.convirgance.jndi.DirectoryFactory
-Djava.naming.provider.url=memory:
```

Then `DBMS.lookup("jdbc/petclinic")` retrieves the bound data source directly:

```java
DBMS dbms = DBMS.lookup("jdbc/petclinic");
```

### Helper: RegisterDirectory

`com.invirgance.convirgance.jndi.util.RegisterDirectory` provides static helpers for registering and looking up data sources without managing a `Context` yourself:

```java
RegisterDirectory.register("jdbc/petclinic", dataSource);

DataSource source = RegisterDirectory.lookupDataSource("jdbc/petclinic");
```

- `register` uses the current JNDI. If no JNDI provider is available, it bootstraps the in-memory directory through system properties and retries; it throws `NameAlreadyBoundException` if the name is already bound.
- `lookupDataSource` reads from the current JNDI only - it never bootstraps - and returns `null` if JNDI is unavailable or the name is not bound.

### JNDI semantics

- **Composite names**: `jdbc/petclinic` addresses an object inside a `jdbc` subcontext. `bind` and `rebind` create missing intermediate subcontexts automatically. Names are case-sensitive.
- **Lazy bindings**: binding a `Referenceable` object stores its `Reference`; `lookup` resolves `Reference` and `ObjectFactory` bindings through `NamingManager`, so objects can be materialized on demand. `lookupLink` returns the raw binding.
- **Subcontexts**: `createSubcontext` / `destroySubcontext`; `list` / `listBindings` enumerate bindings; `rename` moves bindings, including across parents.
- **Exceptions**: the standard `javax.naming` hierarchy (`NamingException`, `NameNotFoundException`, `NameAlreadyBoundException`, ...).
- **Lifecycle**: a directory is purely in-memory (nothing is persisted), `close()` is a no-op, and each directory is thread-safe. Operations spanning multiple contexts (such as rename) are not atomic.

### Conveniences beyond Context

- `lookup(name, Class<T>)` - type-safe lookup
- `bindDataSource(name, source)` / `lookupDataSource(name)` - data-source shortcuts

## Design notes

- Implements `javax.naming.Context` directly. The `javax.naming` API ships with the JDK, so there is no extra dependency.
- Deliberately in-memory: no persistence, referrals, or remote contexts. This is a naming directory, not a naming service.
- Extensible by composition: bind any object and the directory becomes its local registry.

## Documentation

- [JavaDocs](https://docs.invirgance.com/javadocs/convirgance-jndi/)

## License

Convirgance is available under the MIT License. See [License](LICENSE.md) for more details.