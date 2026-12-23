package io.github.hjjang.leasequeue.demo;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * 두 인스턴스를 띄워 롤링 배포를 재현하는 데모.
 *
 * @author hjjang
 */
@SpringBootApplication
public class DemoApplication {

    public static void main(String[] args) {
        SpringApplication.run(DemoApplication.class, args);
    }
}
