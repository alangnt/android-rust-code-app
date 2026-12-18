package dev.rustrunner.data

data class Example(val title: String, val code: String)

object Examples {
    val all = listOf(
        Example(
            "Hello, world",
            """
            fn main() {
                println!("Hello from Rust on Android!");
            }
            """.trimIndent() + "\n",
        ),
        Example(
            "Fibonacci",
            """
            fn fib(n: u64) -> u64 {
                match n {
                    0 => 0,
                    1 => 1,
                    _ => fib(n - 1) + fib(n - 2),
                }
            }

            fn main() {
                for i in 0..15 {
                    print!("{} ", fib(i));
                }
                println!();
            }
            """.trimIndent() + "\n",
        ),
        Example(
            "Structs and traits",
            """
            trait Shape {
                fn area(&self) -> f64;
                fn name(&self) -> &'static str;
            }

            struct Circle { r: f64 }
            struct Rect { w: f64, h: f64 }

            impl Shape for Circle {
                fn area(&self) -> f64 { std::f64::consts::PI * self.r * self.r }
                fn name(&self) -> &'static str { "circle" }
            }

            impl Shape for Rect {
                fn area(&self) -> f64 { self.w * self.h }
                fn name(&self) -> &'static str { "rectangle" }
            }

            fn main() {
                let shapes: Vec<Box<dyn Shape>> = vec![
                    Box::new(Circle { r: 1.5 }),
                    Box::new(Rect { w: 2.0, h: 3.0 }),
                ];
                for s in &shapes {
                    println!("{:>9}: {:.2}", s.name(), s.area());
                }
            }
            """.trimIndent() + "\n",
        ),
        Example(
            "Iterators and closures",
            """
            fn main() {
                let words = ["apple", "banana", "cherry", "date", "elderberry"];

                let long: Vec<String> = words
                    .iter()
                    .filter(|w| w.len() > 5)
                    .map(|w| w.to_uppercase())
                    .collect();
                println!("Long words: {:?}", long);

                let total: usize = words.iter().map(|w| w.len()).sum();
                println!("Total letters: {}", total);
            }
            """.trimIndent() + "\n",
        ),
        Example(
            "Error handling",
            """
            use std::num::ParseIntError;

            fn parse_and_double(s: &str) -> Result<i32, ParseIntError> {
                let n: i32 = s.trim().parse()?;
                Ok(n * 2)
            }

            fn main() {
                for input in ["21", " 7 ", "abc"] {
                    match parse_and_double(input) {
                        Ok(v) => println!("{:?} -> {}", input, v),
                        Err(e) => eprintln!("{:?} -> error: {}", input, e),
                    }
                }
            }
            """.trimIndent() + "\n",
        ),
        Example(
            "Threads",
            """
            use std::sync::{Arc, Mutex};
            use std::thread;

            fn main() {
                let counter = Arc::new(Mutex::new(0));
                let handles: Vec<_> = (0..8)
                    .map(|_| {
                        let c = Arc::clone(&counter);
                        thread::spawn(move || {
                            for _ in 0..1000 {
                                *c.lock().unwrap() += 1;
                            }
                        })
                    })
                    .collect();

                for h in handles {
                    h.join().unwrap();
                }
                println!("Result: {}", *counter.lock().unwrap());
            }
            """.trimIndent() + "\n",
        ),
        Example(
            "A compile error",
            """
            fn main() {
                let s = String::from("hello");
                let t = s;
                // `s` was moved into `t`, so this does not compile.
                // Tap the line reference in the error to jump here.
                println!("{} {}", s, t);
            }
            """.trimIndent() + "\n",
        ),
    )
}
