package io.github.psm8.archunit.fixtures.switchable.beanlimit.atlimit.app;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
class AtLimitConfiguration {
	@Bean
	String bean1() {
		return "1";
	}

	@Bean
	String bean2() {
		return "2";
	}

	@Bean
	String bean3() {
		return "3";
	}

	@Bean
	String bean4() {
		return "4";
	}

	@Bean
	String bean5() {
		return "5";
	}

	@Bean
	String bean6() {
		return "6";
	}

	@Bean
	String bean7() {
		return "7";
	}

	@Bean
	String bean8() {
		return "8";
	}

	@Bean
	String bean9() {
		return "9";
	}

	@Bean
	String bean10() {
		return "10";
	}

	@Bean
	String bean11() {
		return "11";
	}

	@Bean
	String bean12() {
		return "12";
	}

	@Bean
	String bean13() {
		return "13";
	}

	@Bean
	String bean14() {
		return "14";
	}

	@Bean
	String bean15() {
		return "15";
	}

}
