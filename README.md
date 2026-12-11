<span style="display: flex; align-items: center; justify-content: center;">
    <img src="assets/spektr-logo-1.png" alt="alt text" width="120" />
    <h1 style="padding: 0; margin: 0; font-size: 76px">Spektr DSL</h1>
</span>

A Kotlin DSL library for defining REST and SOAP endpoints. Server implementations load endpoint configurations from external JARs at runtime.

## Installation

Add the dependency to your `build.gradle.kts`, along with the Maven repository the
artifact was published to:

```kotlin
repositories {
    mavenCentral()
    // plus the Maven repository spektr-dsl is published to
}

dependencies {
    implementation("org.khorum.oss.spektr:spektr-dsl:1.0.9")
}
```

## Usage

Implement the `EndpointModule` interface to define your endpoints:

```kotlin
class MyEndpoints : EndpointModule {
    override fun RestEndpointRegistry.configure() {
        get("/api/hello/{name}") { request ->
            val name = request.pathVariables["name"]
            returnBody(mapOf("message" to "Hello, $name!"))
        }

        post("/api/users") { request ->
            DynamicResponse(status = 201, body = mapOf("created" to true))
        }

        delete("/api/users/{id}") { request ->
            returnStatus(204)
        }
    }

    override fun SoapEndpointRegistry.configureSoap() {
        operation("/ws/greeting", "SayHello") { request ->
            SoapResponse(body = soapEnvelope {
                body {
                    element("SayHelloResponse") {
                        element("message") { content = "Hello from SOAP!" }
                    }
                }
            }.toPrettyString())
        }
    }
}
```

Register it via ServiceLoader in `META-INF/services/org.khorum.oss.spektr.dsl.EndpointModule`:
```
com.example.endpoints.MyEndpoints
```

## REST DSL

### HTTP Methods

```kotlin
get("/path") { request -> returnBody(data) }
post("/path") { request -> returnBody(data) }
put("/path") { request -> returnBody(data) }
patch("/path") { request -> returnBody(data) }
delete("/path") { request -> returnStatus(204) }
options("/path") { request -> returnBody(data) }
```

### Request Properties

```kotlin
request.pathVariables   // Map<String, String> - path parameters
request.queryParams     // Map<String, List<String>> - query string
request.headers         // Map<String, List<String>> - HTTP headers
request.body            // String? - request body
```

### Response Helpers

```kotlin
// Return JSON body with 200 status
returnBody(mapOf("key" to "value"))

// Return specific status code (no body)
returnStatus(204)

// Builder DSL for full control
returnResponse {
    status = 201
    header("Location", "/api/users/123")
    body = mapOf("id" to "123")
}
```

### Full Response Control

```kotlin
DynamicResponse(
    status = 201,
    body = mapOf("key" to "value"),
    headers = mapOf("X-Custom" to "value")
)
```

### Error Scenarios

```kotlin
errorOn(
    method = HttpMethod.GET,
    path = "/api/error",
    status = 500,
    body = mapOf("error" to "Something went wrong")
)
```

### Conditional Response Options

```kotlin
returnResponse {
    options {
        badRequest(name == null, mapOf("error" to "name required"))
        notFound(!exists, mapOf("error" to "not found"))
        ok(mapOf("name" to name))
    }
}
```

## SOAP DSL

### Defining Operations

```kotlin
override fun SoapEndpointRegistry.configureSoap() {
    operation("/ws/myservice", "MyAction") { request ->
        SoapResponse(body = "<MyResponse>...</MyResponse>")
    }
}
```

### SOAP Request Properties

```kotlin
request.headers     // Map<String, List<String>> - HTTP headers
request.soapAction  // String - the SOAPAction value
request.body        // String? - raw SOAP XML body
```

### SOAP Response

```kotlin
SoapResponse(
    status = 200,
    body = "<soap:Envelope>...</soap:Envelope>",
    headers = mapOf("X-Custom" to "value")
)
```

### SOAP Envelope Builder

Build SOAP XML responses programmatically instead of using raw strings:

```kotlin
val envelope = soapEnvelope {
    version = SoapVersion.V1_2
    envelopePrefix = "env"

    namespaces {
        ns("xmlns:ns" to "http://example.com/api")
    }

    header {
        element("ns:token") { content = "abc123" }
    }

    body {
        element("ns:GetUserResponse") {
            element("user") {
                element("name") { content = "John Doe" }
                element("email") { content = "john@example.com" }
            }
        }
    }
}

println(envelope.toPrettyString())
```

The default SOAP version is `V1_2`. The builder supports SOAP 1.1 and 1.2.

### Element Features

Elements support attributes, CDATA, raw XML, and conditional rendering:

```kotlin
body {
    element("ns:User") {
        attribute("id", "123")
        element("name") { content = "John Doe" }
        element("bio") { cData("Likes <coding> & 'testing'") }
        // rawXml is written as is, with no escaping: use it only for trusted, pre-built markup
        element("notes") { rawXml("<custom>pre-built XML</custom>") }
    }

    // Optional elements are omitted when empty
    optional("ns:nickname") { }

    // Nillable elements render as <middleName xsi:nil="true"/> when empty
    // (keeping their attributes, and declaring xmlns:xsi when the envelope doesn't)
    nillable("ns:middleName") { }

    // List containers for repeating elements
    list("users") {
        element("user") { content = "Alice" }
        element("user") { content = "Bob" }
    }
}
```

Text, attribute values, namespace URIs and CDATA are escaped, so values taken from a request are
safe to pass in. Element, attribute and prefix names are checked against the XML name rules, and
an invalid name throws `IllegalArgumentException`. Build names from fixed strings, not request data.

### SOAP Fault Responses

Build fault responses using the `fault` block on the envelope (mutually exclusive with `body`):

**SOAP 1.2 Fault:**

```kotlin
soapEnvelope {
    fault {
        code {
            value("env:Sender")
            subcode("ns:InvalidInput")
        }
        reason {
            text = "Invalid request parameters"
            lang = "en"
        }
        node("http://example.com/service")
        role("http://example.com/role")
        detail {
            element("ns:errorCode") { content = "ERR_400" }
        }
    }
}
```

**SOAP 1.1 Fault:**

```kotlin
soapEnvelope {
    version = SoapVersion.V1_1
    fault {
        faultCode("soap:Server")
        faultString("Internal server error")
        faultActor("http://example.com/service")
        detail {
            element("errorCode") { content = "ERR_500" }
        }
    }
}
```

Faults can also be added inside a `body` block alongside other elements.

## Publishing

Releases go to Maven Central through the Central Portal, using the
[vanniktech maven-publish](https://vanniktech.github.io/gradle-maven-publish-plugin/central) plugin.

**Cut a release:** `VERSION` on `main` holds the next version. Run Actions → **Create Release**
→ Run workflow. It tags `main` as `v` + `VERSION` (a trailing `-SNAPSHOT` is dropped), creates the
GitHub release and starts `release.yml` on that tag. Publishing a release from the GitHub Releases
page, with a tag matching `VERSION` on `main`, starts it too.

`release.yml` checks the tag matches `VERSION` and is on `main`, runs the build, tests and detekt,
publishes to Maven Central, creates the GitHub release, and bumps `VERSION` on `main` to the next
patch. Until the Maven Central secrets exist, the Central step is skipped with a warning.

The workflows call the shared reusable workflows in
[khorum-tech/public-cicd](https://github.com/khorum-tech/public-cicd).

**Test the setup by hand:** Actions → **Publish** → Run workflow.

- `dry-run` builds the jar, sources, javadoc and POM into a throwaway local repo and attaches them
  to the run (signed when `GPG_SIGNING_KEY` is set). Needs no Sonatype account.
- `snapshot` publishes `VERSION-SNAPSHOT` (for example `1.1.0-SNAPSHOT`) to the Central Portal
  snapshot repository, `https://central.sonatype.com/repository/maven-snapshots/`. It uses up no
  release version. Turn on "Enable SNAPSHOTs" for the `org.khorum.oss` namespace in the Portal first.
- `upload` sends a deployment to the Central Portal without releasing it. Check it under
  Deployments on central.sonatype.com, then drop it or publish it.

Secrets (repo or `khorum-tech` org level): `MAVEN_CENTRAL_USERNAME` and `MAVEN_CENTRAL_PASSWORD`
(a Central Portal user token), `GPG_SIGNING_KEY` and `GPG_SIGNING_PASSWORD`.

Locally, `./gradlew publishToMavenLocal` works with no credentials. To sign, set the
`signingInMemoryKey` / `signingInMemoryKeyPassword` Gradle properties.

## License

MIT