---
name: Android-Build in Replit
description: Unterschiedliche glibc-Versionen von Host-Compiler und JVM bei nativen Tests in Replit
---

Native Host-Tests können trotz erfolgreichem Kompilieren an inkompatiblen glibc-Versionen von Nix-Compiler und laufender JVM scheitern.

**Why:** Der Compiler verwendete eine neuere glibc als die JVM; explizites Linken von libm führte beim Laden der JNI-Bibliothek zu einem Versionsfehler. Die benötigten Mathe-Symbole waren bereits im JVM-Prozess verfügbar.

**How to apply:** Bei nativen Ladefehlern Compiler- und JVM-Laufzeit getrennt prüfen. Diese Beobachtung betrifft nur Host-Tests, nicht die Android-NDK-Bibliothek.
