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

package software.amazon.smithy.openapi.fromsmithy.protocols

import software.amazon.smithy.model.Model
import software.amazon.smithy.model.node.Node
import software.amazon.smithy.model.shapes._
import software.amazon.smithy.model.traits.JsonNameTrait

final class ExamplePropertyNamesSpec extends munit.FunSuite {

  private val model = Model
    .assembler()
    .addUnparsedModel(
      "test.smithy",
      """|$version: "2"
         |namespace test
         |
         |structure Thing {
         |  @jsonName("display_name")
         |  displayName: String
         |  @jsonName("owner_info")
         |  owner: Person
         |  tags: Tags
         |  kind: Kind
         |  labels: Labels
         |  extra: Document
         |}
         |
         |structure Person {
         |  @jsonName("first_name")
         |  firstName: String
         |  lastName: String
         |}
         |
         |list Tags { member: Tag }
         |
         |structure Tag {
         |  @jsonName("tag_key")
         |  key: String
         |  value: String
         |}
         |
         |union Kind {
         |  @jsonName("by_sku")
         |  bySku: Sku
         |}
         |
         |structure Sku {
         |  @jsonName("sku_code")
         |  skuCode: String
         |}
         |
         |map Labels { key: String, value: Tag }
         |""".stripMargin
    )
    .assemble()
    .unwrap()

  private val thing = model.expectShape(ShapeId.from("test#Thing"))

  private val jsonName: MemberShape => String = member =>
    member
      .getTrait(classOf[JsonNameTrait])
      .asScala
      .map(_.getValue)
      .getOrElse(member.getMemberName)

  private val names = new ExamplePropertyNames(model, jsonName)

  private def check(
      names: ExamplePropertyNames,
      shape: Shape,
      input: String,
      expected: String
  ): Unit =
    assertEquals(
      Node.printJson(names.rename(shape, Node.parse(input))),
      Node.printJson(Node.parse(expected))
    )

  test("renames keys at every depth: structure, list, union and map") {
    check(
      names,
      thing,
      """{"displayName":"Widget",
         |"owner":{"firstName":"Ada","lastName":"Lovelace"},
         |"tags":[{"key":"color","value":"red"}],
         |"kind":{"bySku":{"skuCode":"SKU-1"}},
         |"labels":{"primary":{"key":"size","value":"L"}}}""".stripMargin,
      """{"display_name":"Widget",
         |"owner_info":{"first_name":"Ada","lastName":"Lovelace"},
         |"tags":[{"tag_key":"color","value":"red"}],
         |"kind":{"by_sku":{"sku_code":"SKU-1"}},
         |"labels":{"primary":{"tag_key":"size","value":"L"}}}""".stripMargin
    )
  }

  test("keeps keys that do not name a member, and document values as written") {
    check(
      names,
      thing,
      """{"unknown":{"firstName":"stays"},
         |"extra":{"displayName":"stays","nested":{"firstName":"stays"}}}""".stripMargin,
      """{"unknown":{"firstName":"stays"},
         |"extra":{"displayName":"stays","nested":{"firstName":"stays"}}}""".stripMargin
    )
  }

  test(
    "a member's value wins over a key that already spells its property name, in either order"
  ) {
    check(
      names,
      thing,
      """{"owner":{"firstName":"member","first_name":"stray"}}""",
      """{"owner_info":{"first_name":"member"}}"""
    )
    check(
      names,
      thing,
      """{"owner":{"first_name":"stray","firstName":"member"}}""",
      """{"owner_info":{"first_name":"member"}}"""
    )
  }

  test("follows the naming function rather than the jsonName trait") {
    val upper = new ExamplePropertyNames(model, _.getMemberName.toUpperCase)
    check(
      upper,
      thing,
      """{"displayName":"Widget","owner":{"firstName":"Ada"}}""",
      """{"DISPLAYNAME":"Widget","OWNER":{"FIRSTNAME":"Ada"}}"""
    )
    val memberNames = new ExamplePropertyNames(model, _.getMemberName)
    check(
      memberNames,
      thing,
      """{"displayName":"Widget","owner":{"firstName":"Ada"}}""",
      """{"displayName":"Widget","owner":{"firstName":"Ada"}}"""
    )
  }

  test("leaves a value whose kind does not match the shape untouched") {
    check(
      names,
      thing,
      """{"owner":"not an object","tags":{"key":"x"},"kind":[1,2]}""",
      """{"owner_info":"not an object","tags":{"key":"x"},"kind":[1,2]}"""
    )
  }
}
