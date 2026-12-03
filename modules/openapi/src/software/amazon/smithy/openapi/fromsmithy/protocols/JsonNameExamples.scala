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
import software.amazon.smithy.model.node._
import software.amazon.smithy.model.shapes._
import software.amazon.smithy.model.traits.JsonNameTrait

import java.util
import scala.jdk.CollectionConverters._

/** Rewrites an example value so that its object keys are the names the JSON
  * wire format uses. Examples are authored with Smithy member names, because
  * that is what the examples validator checks them against, while the schema an
  * example sits next to names each property by its `jsonName` when one is set.
  * Keys that do not name a member of the shape are kept as written.
  */
private[protocols] object JsonNameExamples {

  def rename(model: Model, shape: Shape, node: Node): Node =
    shape match {
      case member: MemberShape =>
        rename(model, model.expectShape(member.getTarget), node)
      case structure: StructureShape =>
        renameObject(model, structure.getAllMembers, node)
      case union: UnionShape =>
        renameObject(model, union.getAllMembers, node)
      case collection: CollectionShape =>
        node.asArrayNode.asScala match {
          case Some(array) =>
            val elements = array.getElements.asScala
              .map(element => rename(model, collection.getMember, element))
            Node.fromNodes(elements.asJava)
          case None => node
        }
      case map: MapShape =>
        node.asObjectNode.asScala match {
          case Some(obj) =>
            val builder = Node.objectNodeBuilder
            obj.getMembers.asScala.foreach { case (key, value) =>
              builder.withMember(key, rename(model, map.getValue, value))
            }
            builder.build
          case None => node
        }
      case _ => node
    }

  private def renameObject(
      model: Model,
      members: util.Map[String, MemberShape],
      node: Node
  ): Node =
    node.asObjectNode.asScala match {
      case Some(obj) =>
        val builder = Node.objectNodeBuilder
        obj.getMembers.asScala.foreach { case (key, value) =>
          Option(members.get(key.getValue)) match {
            case Some(member) =>
              val name = member
                .getTrait(classOf[JsonNameTrait])
                .asScala
                .map(_.getValue)
                .getOrElse(key.getValue)
              builder.withMember(name, rename(model, member, value))
            case None =>
              builder.withMember(key, value)
          }
        }
        builder.build
      case None => node
    }
}
