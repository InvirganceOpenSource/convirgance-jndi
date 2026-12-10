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

import com.invirgance.convirgance.ConvirganceException;

/**
 * The base class for all exceptions thrown by {@link Directory} operations.
 * It extends {@link ConvirganceException}, so callers may catch either type.
 *
 * @author jbanes
 */
public class NamingException extends ConvirganceException
{

    /**
     * Creates an exception with the given detail message.
     *
     * @param message The detail message
     */
    public NamingException(String message)
    {
        super(message);
    }

    /**
     * Creates an exception with the given detail message and cause.
     *
     * @param message The detail message
     * @param cause The underlying cause
     */
    public NamingException(String message, Throwable cause)
    {
        super(message, cause);
    }
}