package com.selassies.table.web;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

// Put on a controller to have a value that cannot be read (such as "date": "tomorrow") reported
// as a 400 naming the field, by UnreadableRequestHandler. The original controllers do not carry it,
// so they keep the error responses the booking app already relies on.
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface ReportsUnreadableFields {
}
