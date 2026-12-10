# Convirgance (JNDI)

![Version](https://img.shields.io/badge/Version-pre&dash;release-blue) ![License](https://img.shields.io/badge/License-MIT-green) ![Repository](https://img.shields.io/badge/Platform-Java-gold)

A lightweight, in-memory naming directory inspired by JNDI. Register objects - primarily `javax.sql.DataSource` instances - under simple names, then look them up from anywhere in your application. No application server, no `javax.naming`, no XML: just a thread-safe directory with JNDI-flavored semantics.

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

### Data sources

The primary use case is registering data sources by name:

```java
Directory directory = new Directory();
directory.bindDataSource("jdbc/petclinic", dataSource);
```

Look them up wherever they are needed and hand them to Convirgance (Core):

```java
DataSource source = directory.lookupDataSource("jdbc/petclinic");
DBMS dbms = new DBMS(source);

Iterable<JSONObject> results = dbms.query(new Query("select id, name from customers"));
```

### Anything else

Any object can be bound and looked up by name:

```java
directory.bind("queries/customers", new Query("select id, name from customers"));

Query query = directory.lookup("queries/customers", Query.class);
```

### Managing bindings

| Method | Description |
|---|---|
| `bind(name, object)` | Binds a name; throws `NameAlreadyBoundException` if the name is already taken |
| `rebind(name, object)` | Binds a name, replacing any existing binding |
| `unbind(name)` | Removes a binding; throws `NameNotFoundException` if the name is not bound |
| `lookup(name)` | Returns the bound object; throws `NameNotFoundException` if the name is not bound |
| `lookup(name, type)` | Type-safe lookup; throws `NamingException` if the bound object is not of the expected type |
| `bound(name)` | Checks whether a name is bound |
| `list()` | Returns all `Binding` entries (name, object, bound time), sorted by name |
| `size()` / `clear()` | Inspects or empties the directory |

Names are trimmed and case-insensitive (`JDBC/MyDB` and `jdbc/mydb` refer to the same binding). Directories are independent of each other, and each instance is thread-safe.

## Design notes

- Deliberately lightweight: no dependency on `javax.naming`, and no subcontexts, referrals, or marshalling. This is a naming directory, not a naming service.
- In-memory only: bindings live for the lifetime of the `Directory` instance.
- Extensible by composition: bind any object and the directory becomes its local registry.

## Documentation

- [JavaDocs](https://docs.invirgance.com/javadocs/convirgance-jndi/)

## License

Convirgance is available under the MIT License. See [License](LICENSE.md) for more details.