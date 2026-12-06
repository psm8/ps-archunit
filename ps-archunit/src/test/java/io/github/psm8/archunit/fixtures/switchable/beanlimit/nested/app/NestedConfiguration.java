package io.github.psm8.archunit.fixtures.switchable.beanlimit.nested.app;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
class NestedConfiguration {
	@Configuration(proxyBeanMethods = false)
	static class Part1 {
		@Bean
		String part1Bean1() {
			return "1";
		}

		@Bean
		String part1Bean2() {
			return "2";
		}

		@Bean
		String part1Bean3() {
			return "3";
		}

		@Bean
		String part1Bean4() {
			return "4";
		}

		@Bean
		String part1Bean5() {
			return "5";
		}

		@Bean
		String part1Bean6() {
			return "6";
		}

		@Bean
		String part1Bean7() {
			return "7";
		}

		@Bean
		String part1Bean8() {
			return "8";
		}

		@Bean
		String part1Bean9() {
			return "9";
		}

		@Bean
		String part1Bean10() {
			return "10";
		}

	}

	@Configuration(proxyBeanMethods = false)
	static class Part2 {
		@Bean
		String part2Bean1() {
			return "1";
		}

		@Bean
		String part2Bean2() {
			return "2";
		}

		@Bean
		String part2Bean3() {
			return "3";
		}

		@Bean
		String part2Bean4() {
			return "4";
		}

		@Bean
		String part2Bean5() {
			return "5";
		}

		@Configuration(proxyBeanMethods = false)
		static class Deeper {
			@Bean
			String part2Bean6() {
				return "6";
			}

			@Bean
			String part2Bean7() {
				return "7";
			}

			@Bean
			String part2Bean8() {
				return "8";
			}

			@Bean
			String part2Bean9() {
				return "9";
			}

			@Bean
			String part2Bean10() {
				return "10";
			}
		}
	}

}
