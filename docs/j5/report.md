# Phase J5a — the CDI modules: report

| | |
|---|---|
| Phase | The first half of J5 of docs/ARCHITECTURE.md 21.2: the CDI modules. The second half, the policy's bridge, follows the Property Policy |
| Started | 2026-12-06, at the owner's "ich glaub wir können mit de json mapper weitermachen" after J4 |
| Owner's decisions | Q-J3 on 2026-12-06, "Ja, genauso machen, ohne alternative": the CDI modules now, then the Property Policy's architecture on paper, then the policy, then the bridge. The same message approved publishing `scala-ee-validation-cdi` from Validation's master (`393c8d5`, JVM and Scala.js) to `~/.ivy2/local` for this phase's test. Earlier the same day: besides readable and writable the policy has to carry `ManagedProperty` of the application, "wie im anjunar stack backend" (11.3, rows 11 to 13) |
| State | Implemented and verified on Windows, Scala 3.9.0 and 3.10.1; committed locally on `master`, not pushed |
| Acceptance (21.2) | J5a: A-J9; request-scoped resolver and access control: **met** (section 3) |
| Evidence | `docs/j5/evidence/`, cited as E-J8 |

## 1. The result in brief

* **The mapper is a CDI bean built from beans** (16.3). `scala-ee-json-mapper-cdi` adds a `JsonMapper` bean, unless the application declares one, from the `AccessControl` bean, which is required, and the `EntityResolver`, `NamingStrategy`, `Unwrapper`, `PropertyResolver` and `ObjectValidator` beans that resolve, with `JsonMapperCustomizer` beans last. A missing or ambiguous access control fails the deployment with a message that says what to declare.
* **Validation joins under CDI without either module knowing the other's CDI module.** `scala-ee-json-mapper-validation-cdi` gives the mapper an `ObjectValidator` on the `ValidatorFactory` bean, gives that factory the mapper's JSON names, and adapts Validation's `Unwrapper` bean for the mapper, so that one bean serves both (16.2, F-J4-3). It depends on Validation's core, not on `scala-ee-validation-cdi`.
* **Request-bound beans answer per request** (A-J9, verified). A request-scoped access control made by a producer from the request's user, a request-scoped `final class` access control with a cache of its own, and a request-scoped resolver class answer for the request in which the mapper is called; outside a request the call fails with CDI's `ContextNotActiveException`.
* **The mapper bean is `@Singleton`, not `@ApplicationScoped`** as draft 0.7 proposed (F-J5-1). A normal scope needs a client proxy, a client proxy for a trait needs the trait's descriptor, and the descriptor of `JsonMapper` costs 13.6 kB gzip in every program that links the mapper, the browser's included. The mapper is immutable and shared and gains nothing from a proxy.
* **Two SPI traits are described** (`@reflect` on `AccessControl` and `EntityResolver`), so that their client proxies exist: 3.9 kB gzip in every program (F-J5-2).
* **The CDI conformance program prints the same 54 lines on HotSpot, in a native image and on Node.js after `fastLinkJS` and `fullLinkJS`**, identical to 7 golden files, on Scala 3.9.0; on 3.10.1 on HotSpot and Node.js too. It passed on all four targets at its first run. The mapper's and the JSON layer's programs are unchanged.

## 2. What was built

| Path | Content |
|---|---|
| `mapper-cdi/…/mapper/cdi/JsonMapperExtension.scala` | `JsonMapperCustomizer`; `JsonMapperExtension`: notes an application's own `@Default` mapper (`ProcessBean`), adds the `@Singleton` mapper bean (`AfterBeanDiscovery`), reports a missing or ambiguous `AccessControl` bean (`AfterDeploymentValidation`); `JsonMapperExtension.mapper(lookup)`, the mapper from the beans |
| `mapper-validation-cdi/…/validation/cdi/MapperValidationExtension.scala` | `MapperValidationExtension`: the `@Dependent` beans `ObjectValidator`, `PropertyNameProvider` and the mapper's `Unwrapper`, each unless the application declares one |
| `mapper-validation/…/validation/MapperValidation.scala` | `objectValidator(factory)`, public: the validator `validation(factory)` installs, for a builder that gets it as a bean |
| `mapper/…/spi/AccessControl.scala`, `…/spi/Resolver.scala` | `@reflect` on `AccessControl` and `EntityResolver` (15.3) |
| `mapper-cdi-tests/…/cdi/tests/Fixtures.scala` | The deployments' beans: models, access controls (application-scoped, ambiguous, request-scoped by a producer and as a class with a cache), the current user, a request-scoped resolver, SPI beans, a customizer, the application's own mapper and validator, Validation's customizer and unwrapper, a bean that injects the mapper |
| `mapper-cdi-tests/…/cdi/tests/Main.scala`, `mapper-cdi-tests/golden/` | The conformance program and its golden files: `cdi-mapper-bean`, `cdi-deployment-problems`, `cdi-own-beans`, `cdi-request-scope`, `cdi-spis`, `cdi-validation`, `cdi-validation-unwrapper` |
| `build.sbt` | The modules `scalaEeJsonMapperCdi`, `scalaEeJsonMapperValidationCdi` (JVM and Scala.js) and `scalaEeJsonMapperCdiTests`; CDI 1.0.0-SNAPSHOT; the proxy shapes of the two SPI traits; the task `cdiConformanceCheck`; the scans of both modules |

`JsonMapperExtension.scala` has 102 lines, `MapperValidationExtension.scala` 92. The mapper's main code is unchanged but for the two annotations; the validation module gains `objectValidator`.

## 3. Acceptance

### 3.1 A-J9: the mapper bean and request-scoped beans behind client proxies

`cdi-request-scope` runs one deployment with a request-scoped `CurrentUser`, an access control that a producer makes request-scoped from it (`OwnerAccess`, which shows `emailAddress` to "ann" only), and a request-scoped `RequestStore` as the resolver. The mapper is one instance for the container; what it asks reaches the current request's instances:

```
the request of ann: {"id":7,"nickName":"ada","emailAddress":"ada@example.org"}
the request of bob: {"id":7,"nickName":"ada"}
outside a request: ContextNotActiveException: No request context (@RequestScoped) is active on thread main
ok   the request's resolver gives its object
read in the request that holds member 7: {"id":1,"name":"core","members":[{"id":7,"nickName":"ada2"}]}
read in another request: JsonMappingException: [{"path":["members",0],"code":"reference-refused",...}]
```

A second deployment does the same with `CachingAccess`, a request-scoped `final class` with a map of answers per request, as a policy's cache would be (the application's `ManagedVisibilityContext`). CDI cannot subclass a final class and proxies it through its traits, here `AccessControl` (CDI 7.2): the log says that its client proxy is no `CachingAccess`. The access control by producer reaches the trait's proxy as well. That is why the trait is described (F-J5-2). The resolver class, and the same caching class written without `final`, get a proxy of their own class, generated in the application's module, and would need no descriptor of the trait.

### 3.2 The deployment

`cdi-mapper-bean`: the mapper bean resolves, is injected without a proxy and once per container, writes and reads, and a bean that injects it uses the same mapper. `cdi-deployment-problems`: without an access control, and with two, the deployment fails before any request, with CDI's code for a problem an extension adds:

```
C299 error com.anjunar.scalaee.json.mapper.cdi.JsonMapperExtension: added in AfterDeploymentValidation: java.lang.IllegalStateException: JsonMapper needs an AccessControl bean (docs/ARCHITECTURE.md 6.2, 16.3): declare one, for example @Produces @ApplicationScoped def access: AccessControl = AccessControl.permitAll
C299 error ...: JsonMapper needs one AccessControl bean (16.3), found 2: producer property ...OpenAccess.access, producer property ...SecondAccess.access
```

`cdi-own-beans`: the application's own mapper is used as it is, and needs no access control bean; the application's own `ObjectValidator` replaces the module's; without a Validation unwrapper no mapper unwrapper is added. `cdi-spis`: a `NamingStrategy`, an `Unwrapper` and a `PropertyResolver` bean and a `JsonMapperCustomizer` (`longAsString`) shape the mapper.

### 3.3 Validation under CDI

`cdi-validation` deploys Validation's `ValidationExtension` beside the two extensions, with snake case names and a `ValidatorFactoryCustomizer` that installs `PropertyValueAccess`. The mapper validates with the factory bean; the document's violations carry JSON names, `@JsonProperty("e_mail")` and the strategy's `nick_name` and `home_page`; Validation's own `Validator` bean names the same way, because its factory took the module's `PropertyNameProvider`; the schema for `Create` carries the constraints. A second deployment uses the factory before the mapper exists: the names provider looks the mapper up at the first name, and the mapper, created then, finds the factory already built (F-J5-3).

`cdi-validation-unwrapper`: with Validation's `Unwrapper` bean only, the mapper gets it adapted and writes what is behind a proxy, and Validation validates what is behind it; with the application's own mapper unwrapper beside it, nothing is adapted and the application's is used.

### 3.4 Platforms, tests and scans

* **The CDI conformance program**: 7 scenarios, 54 lines, identical on HotSpot, in a native image and on Node.js after `fastLinkJS` and `fullLinkJS` on 3.9.0 (`cdi-conformance-summary-3.9.0.txt`), and on HotSpot and Node.js on 3.10.1 (`cdi-conformance-summary-3.10.1.txt`). The native image needs no metadata file, as CDI promises.
* **The mapper's program** (J2 to J4): 42 scenarios, 877 lines, unchanged on every target with the two new annotations (`mapper-conformance-summary-3.9.0.txt`); **the JSON layer's** (J1): 11 scenarios, 339 lines, unchanged (`json-conformance-summary-3.9.0.txt`).
* **The unit tests** of the JSON layer and the mapper are green on HotSpot and Node.js, on 3.9.0 and 3.10.1 (`tests-3.9.0.txt`, `tests-3.10.1.txt`).
* **`forbiddenApiCheck`**: the CDI module's 3 class files, 176 references, 0 violations; the validation CDI module's 3 class files, 149 references, 0 violations. The scans read the modules' own class files, not the descriptors and proxies Reflection generates into them, as for J2 to J4. Both may reference CDI's API, the mapper's and its siblings' public API; neither CDI's runtime, nor a package `internal`, nor `scala-ee-validation-cdi` (`forbidden-api-scan-cdi.txt`, `forbidden-api-scan-validation-cdi.txt`). The scans of J1 to J4 pass unchanged.

### 3.5 What the descriptors cost

Measured on the mapper's conformance program, `fullLinkJS`, Scala 3.9.0, `main.js` raw and with `gzip -9`:

| The core describes | Raw | gzip | Difference (gzip) |
|---|---|---|---|
| no trait (J4) | 6,281,234 | 804,039 | — |
| `AccessControl`, `EntityResolver` (J5a) | 6,309,127 | 807,916 | +3,877 |
| `JsonMapper`, which reaches the two SPI traits | 6,391,615 | 817,666 | +13,627 |

The program is large because it holds every scenario and the time-zone database; the differences are what a program pays for the descriptors, whatever its size.

## 4. Findings

| Id | Finding | Consequence |
|---|---|---|
| F-J5-1 | **A client proxy for a trait needs the trait's descriptor.** Reflection registers no proxy shape for an undescribed trait (R131), and CDI then refuses the bean at deployment (C205, `UnproxyableResolutionException`). Describing `JsonMapper` costs 13.6 kB gzip, 110 kB raw, in every program that links the mapper (3.5); Validation pays the same for its `Validator`. | The mapper bean is `@Singleton`: one instance per container, injected directly. An immutable, thread-safe mapper loses nothing; an application's own producer is `@Singleton` or `@Dependent` too, or describes the trait in a module of its own. 16.3 revised |
| F-J5-2 | **Describing a trait describes what its signatures reach.** With `@reflect` on `JsonMapper`, `AccessControl` and `EntityResolver` were described through it, and their shapes worked without an annotation of their own. Without it, a producer of a request-scoped access control or resolver has no proxy, nor has a request-scoped `final class` that implements one; a class CDI can subclass is proxied as itself and needs none. | `@reflect` on the two SPI traits: 3.9 kB gzip with what they reach (`ObjectAccess`, `ObjectState`, `ReferenceRequest`, `Resolution`). The bridge to the policy will likely be a producer, `policy.accessFor(identity)` (11.3, row 4), and Scala classes are often final (3.1). Whether this cost matters in the browser is the owner's call, as for F-J3 |
| F-J5-3 | **Factory, names, mapper and validator form a cycle.** The factory takes the names provider, the names come from the mapper, the mapper takes the validator, the validator holds the factory. | The names provider looks the mapper bean up at each name, not when it is made. Built in either order: the mapper first, or the factory first (3.3). Draft 0.7's names from the builder are not needed under CDI |
| F-J5-4 | **CDI does not see the mapper's need of an access control.** The synthetic bean looks its beans up when it is produced, so CDI's resolution checks of injection points do not cover them, and `BeanManager.resolve` throws `AmbiguousResolutionException` for two beans rather than answering `None`. | The extension checks in `AfterDeploymentValidation`: no bean, or more than one after alternatives, is a deployment problem (3.2) |
| F-J5-5 | **`scala-ee-validation-cdi` does not read Property's holders as values.** Its factory keeps the default value access; holders are read as logical values only with `PropertyValueAccess` (Val. 9.3), which the mapper's factory needs (16.2). | The application installs `PropertyValueAccess` with a `ValidatorFactoryCustomizer`, as the program does; 16.3 says so. The module could contribute that customizer only by depending on `scala-ee-validation-cdi`, which it avoids |
| F-J5-6 | **The factory under CDI cascades.** It is the application's, built for other uses too. | Nothing to do: the module keeps each call's own violations (F-J4-2), at the cost of the cascade's work; `NoCascade` is not installed |

## 5. Decisions taken in J5a

Recorded in draft 0.8 of the architecture, which cites this report:

1. **The order of Q-J3**: the CDI modules, then the policy's architecture, then the policy, then the bridge. ADR-J07 is accepted.
2. **Two CDI modules**: `-cdi` on CDI's API only; `-validation-cdi` for what joins the mapper and Validation, on Validation's core, not on its CDI module (4.1).
3. **The mapper bean is `@Singleton`** (F-J5-1); its proxy shape is not registered.
4. **`@reflect` on `AccessControl` and `EntityResolver`**, their shapes registered in `-cdi` (F-J5-2).
5. **An access control bean is required**, checked at deployment; the other SPIs are used if they resolve; `JsonMapperCustomizer` beans last, in no defined order, as Validation's customizers.
6. **The names provider looks the mapper up at each name** (F-J5-3).
7. **The module's beans are `@Dependent`** and give way to an application's own `@Default` bean of the same type; an object that implements both unwrapper traits is both beans, and nothing is adapted.

## 6. Reproducing

```
sbt "test; forbiddenApiCheck; conformanceCheck; mapperConformanceCheck; cdiConformanceCheck"
SCALA_EE_SCALA_VERSION=3.10.1 SCALA_EE_SKIP_NATIVE_IMAGE=1 sbt "test; forbiddenApiCheck; conformanceCheck; mapperConformanceCheck; cdiConformanceCheck"
```

The sbt server reads environment variables when it starts: `sbt shutdown` first. Scala EE CDI 1.0.0-SNAPSHOT (API, runtime and test kit) and Validation 1.0.0-SNAPSHOT (core, `-property` and `-cdi`, JVM and Scala.js) must be in `~/.ivy2/local`.

## 7. Evidence (E-J8)

| File | Content |
|---|---|
| `cdi-conformance-summary-3.9.0.txt` | The CDI program on the four targets on 3.9.0, with the tool versions |
| `cdi-conformance-summary-3.10.1.txt` | HotSpot and Node.js on 3.10.1 |
| `mapper-conformance-summary-3.9.0.txt`, `json-conformance-summary-3.9.0.txt` | The mapper's and the JSON layer's programs, unchanged |
| `tests-3.9.0.txt`, `tests-3.10.1.txt` | The unit tests on HotSpot and Node.js |
| `forbidden-api-scan-cdi.txt`, `forbidden-api-scan-validation-cdi.txt` | The scans of the two modules' class files |
| `undescribed-trait-shapes.txt` | Reflection's warnings R131 and CDI's refusal when the traits are not described (F-J5-1, F-J5-2) |
| `bundle-sizes.txt` | The measurements of 3.5 |

## 8. Next

The Property Policy's architecture, on paper, in its own repository's terms (Q-J3, step 2), with the thirteen points of 11.3, among them the owner's `ManagedProperty`: per-user visibility as data loaded per request, the same rule as a query predicate, the owner's link to the setting. Then the policy and J5b, the bridge, which is likely a request-scoped access control; the described `AccessControl` serves it. For the owner: F-J5-2's 3.9 kB gzip in the browser, if it matters; Q-J1, Q-J2 and Q-J14 stay as they were.
