package io.github.bsamsonov.listenreadkit.core;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Target;

/**
 * Public only because another module of the kit uses it. Not a part of the API: it may change or go in any version.
 * {@code tools/check_internal.py} finds the uses of such classes in an app.
 */
@Internal
@Documented
@Target(ElementType.TYPE)
public @interface Internal {}
