package org.springframework.boot.test.context;

import org.springframework.context.annotation.Configuration;

import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

import static java.lang.annotation.ElementType.TYPE;

@Configuration
@Target(TYPE)
@Retention(RetentionPolicy.RUNTIME)
public @interface TestConfiguration {
}
