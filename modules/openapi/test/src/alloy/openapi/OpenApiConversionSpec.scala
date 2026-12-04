/* Copyright 2022 Disney Streaming
 *
 * Licensed under the Tomorrow Open Source Technology License, Version 1.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *    https://disneystreaming.github.io/TOST-1.0.txt
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package alloy.openapi

import _root_.software.amazon.smithy.model.Model

import software.amazon.smithy.model.node.Node
import software.amazon.smithy.openapi.OpenApiConfig
import software.amazon.smithy.openapi.OpenApiVersion

import scala.jdk.CollectionConverters._
import os.ResourcePath
import munit.diff.Printer

final class OpenApiConversionSpec extends munit.FunSuite {

  test("OpenAPI conversion from alloy#simpleRestJson protocol") {
    val model = Model
      .assembler()
      .addImport(getClass().getClassLoader().getResource("foo.smithy"))
      .discoverModels()
      .assemble()
      .unwrap()

    val result = convert(model, None)
      .map(_.contents)
      .map(Node.parse)
      .requireOnly

    val expected = readAndParse(os.resource / "foo.json")

    assertEquals(
      result,
      expected
    )
  }

  test(
    "OpenAPI conversion from alloy#simpleRestJson protocol (3.1.0 with optional feature flags)"
  ) {
    val model = Model
      .assembler()
      .addImport(getClass().getClassLoader().getResource("foo.smithy"))
      .discoverModels()
      .assemble()
      .unwrap()

    val result = convertWithConfig(
      model,
      None,
      buildConfig = _ => {
        val config = new OpenApiConfig()
        config.setVersion(OpenApiVersion.VERSION_3_1_0)
        config.putExtensions {
          val ext = new OpenApiConfigExtension()
          ext.setEnableMultipleExamples(true)
          ext.setEnableOpenEnumsExtension(true)
          ext
        }
        config
      }
    )
      .map(_.contents)
      .map(Node.parse)
      .requireOnly

    val expected = readAndParse(os.resource / "foo_3.1.0.json")

    assertEquals(
      result,
      expected,
      "Values are not the same"
    )
  }

  test(
    "OpenAPI conversion from alloy#simpleRestJson protocol with multiple namespaces"
  ) {
    val model = Model
      .assembler()
      .addImport(getClass().getClassLoader().getResource("foo.smithy"))
      .addImport(getClass().getClassLoader().getResource("bar.smithy"))
      .discoverModels()
      .assemble()
      .unwrap()

    val result = convert(model, Some(Set("bar")))
      .map(_.contents)
      .map(Node.parse)
      .requireOnly

    val expected = readAndParse(os.resource / "bar.json")

    assertEquals(result, expected)
  }

  test(
    "OpenAPI conversion with one namespace excluded and one included"
  ) {
    val model = Model
      .assembler()
      .addImport(getClass().getClassLoader().getResource("baz.smithy"))
      .addImport(getClass().getClassLoader().getResource("bar.smithy"))
      .discoverModels()
      .assemble()
      .unwrap()

    val result = convert(model, Some(Set("baz")))
      .map(_.contents)
      .map(Node.parse)
      .requireOnly

    val expected = readAndParse(os.resource / "baz.json")

    assertEquals(result, expected)
  }

  test("OpenAPI conversion from testJson protocol") {
    val model = Model
      .assembler()
      .addImport(getClass().getClassLoader().getResource("baz.smithy"))
      .discoverModels()
      .assemble()
      .unwrap()

    val result = convert(model, None)
      .map(_.contents)
      .map(Node.parse)
      .requireOnly

    val expected = readAndParse(os.resource / "baz.json")

    assertEquals(result, expected)
  }

  test("OpenAPI conversion configuring the version") {
    val model = Model
      .assembler()
      .addImport(getClass().getClassLoader().getResource("foo.smithy"))
      .discoverModels()
      .assemble()
      .unwrap()

    val result = convertWithConfig(
      model,
      None,
      _ => {
        val config = new OpenApiConfig()
        config.setVersion(OpenApiVersion.VERSION_3_1_0)
        config
      }
    )
      .map(_.contents)
      .map(Node.parse)
      .requireOnly

    val resultOpenApiVersion =
      result.expectObjectNode().expectStringMember("openapi").getValue()

    assertEquals(resultOpenApiVersion, "3.1.0")
  }

  override def printer: Printer = super.printer.orElse {
    Printer(Printer.defaultHeight) { case node: Node =>
      Node.prettyPrintJson(node)
    }
  }

  test("OpenAPI conversion with JSON manipulating config") {
    val model = Model
      .assembler()
      .addImport(getClass().getClassLoader().getResource("foo.smithy"))
      .discoverModels()
      .assemble()
      .unwrap()

    val config = new OpenApiConfig()
    config.setJsonAdd(
      Map[String, Node](
        "/info/title" -> Node.from("Custom title goes here")
      ).asJava
    )
    config.setSubstitutions(
      Map[String, Node]("X-Bamtech-Partner" -> Node.from("X-Foo")).asJava
    )

    val result =
      convertWithConfig(
        model,
        None,
        _ => config
      ).map(_.contents)
        .map(dropWhitespaceInJson)
        .requireOnly

    assert(clue(result).contains("\"title\":\"Custom title goes here\""))
    assert(!clue(result).contains("X-Bamtech-Partner"))
    assert(clue(result).contains("\"name\":\"X-Foo\""))
  }

  test("OpenAPI conversion of date time types") {
    val model = Model
      .assembler()
      .addImport(getClass().getClassLoader().getResource("datetime.smithy"))
      .discoverModels()
      .assemble()
      .unwrap()

    val result =
      convert(model, None)
        .map(_.contents)
        .map(dropWhitespaceInJson)
        .requireOnly

    val expected = List(
      """"localDate":{"type":"string","x-format":"local-date"}""",
      """"localTime":{"type":"string","x-format":"local-time"}""",
      """"localDateTime":{"type":"string","x-format":"local-date-time"}""",
      """"offsetDateTime":{"type":"string","format":"date-time","x-format":"offset-date-time"}""",
      """"offsetTime":{"type":"string","x-format":"offset-time"}""",
      """"zoneId":{"type":"string","x-format":"zone-id"}""",
      """"zoneOffset":{"type":"string","x-format":"zone-offset"}""",
      """"zonedDateTime":{"type":"string","x-format":"zoned-date-time"}""",
      """"year":{"type":"integer","format":"int32","x-format":"year"}""",
      """"yearMonth":{"type":"string","x-format":"year-month"}""",
      """"monthDay":{"type":"string","x-format":"month-day"}""",
      """"duration":{"type":"number","x-format":"duration"}"""
    )

    expected.foreach { expected =>
      assert(result.contains(expected))
    }
  }

  test("OpenAPI conversion of a PATCH operation whose errors carry headers") {
    val model = Model
      .assembler()
      .addUnparsedModel(
        "patch.smithy",
        """|$version: "2"
           |namespace patch
           |use alloy#simpleRestJson
           |
           |@simpleRestJson
           |service ThingService {
           |    version: "0.0.1"
           |    operations: [UpdateThing]
           |}
           |
           |@idempotent
           |@http(method: "PATCH", uri: "/things/{id}")
           |operation UpdateThing {
           |    input := { @required @httpLabel id: String }
           |    errors: [Overloaded, Unavailable]
           |}
           |
           |@error("server")
           |@httpError(503)
           |structure Overloaded {
           |    @httpHeader("Retry-After") @required retryAfter: Integer
           |}
           |
           |@error("server")
           |@httpError(503)
           |structure Unavailable {
           |    @httpHeader("X-Reason") @required reason: String
           |}
           |""".stripMargin
      )
      .discoverModels()
      .assemble()
      .unwrap()

    val headers = convert(model, None)
      .map(_.contents)
      .map(Node.parse)
      .requireOnly
      .expectObjectNode()
      .expectObjectMember("paths")
      .expectObjectMember("/things/{id}")
      .expectObjectMember("patch")
      .expectObjectMember("responses")
      .expectObjectMember("503")
      .expectObjectMember("headers")

    assertEquals(headers.getMembers().keySet().toString, "[Retry-After, X-Reason]")
    headers.getMembers().values().forEach { header =>
      assert(!header.expectObjectNode().getBooleanMemberOrDefault("required", false))
    }
  }

  test("examples use the jsonName of members, at every depth") {
    val model = Model
      .assembler()
      .addImport(
        getClass().getClassLoader().getResource("jsonname-examples.smithy")
      )
      .discoverModels()
      .assemble()
      .unwrap()

    val result =
      convert(model, None)
        .map(_.contents)
        .map(dropWhitespaceInJson)
        .requireOnly

    val expected = List(
      // response document: top-level, nested structure, list element, union
      // member, map values; a document member is left exactly as written
      """"A thing":{"value":{"display_name":"Widget","owner_info":{"first_name":"Ada","last_name":"Lovelace"},"tags":[{"tag_key":"color","tag_value":"red"}],"kind":{"by_sku":{"sku_code":"SKU-1"}},"labels":{"primary":{"tag_key":"size","tag_value":"L"}},"extra":{"firstName":"stays","nested":{"displayName":"stays"}}}}""",
      // error response document
      """"Missing thing":{"value":{"error_message":"no such thing","thing_id":"nope-1"}}""",
      // error response payload and header
      """"Thing locked":{"value":{"first_name":"Mary","last_name":"Shelley"}}""",
      """"Thing locked":{"value":"lock-1"}""",
      // request payload whose target structure uses jsonName
      """"Replace a thing":{"value":{"first_name":"Grace","last_name":"Hopper"}}""",
      // header and path examples are scalars and keep their values
      """"A thing":{"value":"trace-1"}""",
      """"A thing":{"value":"req-1"}""",
      """"A thing":{"value":"abc-123"}"""
    )

    expected.foreach { expected =>
      assert(clue(result).contains(clue(expected)))
    }
    // the only Smithy-named keys left are inside the document member
    def occurrences(key: String): Int =
      java.util.regex.Pattern.quote(key).r.findAllMatchIn(result).size
    assertEquals(occurrences("\"displayName\""), 1, clue(result))
    assertEquals(occurrences("\"firstName\""), 1, clue(result))
    assert(!clue(result).contains("\"errorMessage\""))
    assert(!clue(result).contains("\"lastName\""))
  }

  private def dropWhitespaceInJson(s: String): String =
    Node.printJson(Node.parse(s))

  private def readAndParse(path: ResourcePath) = Node.parse(os.read(path))

  implicit class CollectionOnlyOps[T](private val coll: List[T]) {
    def requireOnly: T = {
      assert(
        coll.size == 1,
        s"Expected exactly 1 element, got ${coll.size}: $coll"
      )
      coll.head
    }
  }

}
