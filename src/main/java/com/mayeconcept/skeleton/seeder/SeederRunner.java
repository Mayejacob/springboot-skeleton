package com.mayeconcept.skeleton.seeder;

import java.util.List;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class SeederRunner {
    private final List<DatabaseSeeder> seeders;

    public SeederRunner(List<DatabaseSeeder> seeders) {
        this.seeders = seeders;
    }

    @Transactional
    public void seed() {
        seeders.forEach(DatabaseSeeder::seed);
    }
}
