package com.anjunar.scalaee.json.mapper.bench.old

import java.util.UUID

import scala.annotation.meta.field

import com.anjunar.json.mapper.provider.DTO
import jakarta.json.bind.annotation.JsonbProperty

// The same document as DTOs of json-mapper 1.2.0, written as its README shows.

class UserDto extends DTO:
  @(JsonbProperty @field) var id: UUID          = null
  @(JsonbProperty @field) var nickName: String  = null
  @(JsonbProperty @field) var firstName: String = null
  @(JsonbProperty @field) var lastName: String  = null
  @(JsonbProperty @field) var email: String     = null

class LinkDto extends DTO:
  @(JsonbProperty @field) var rel: String  = null
  @(JsonbProperty @field) var href: String = null

class PostDto extends DTO:
  @(JsonbProperty @field) var id: UUID                       = null
  @(JsonbProperty @field) var author: UserDto                = null
  @(JsonbProperty @field) var text: String                   = null
  @(JsonbProperty @field) var created: Long                  = 0L
  @(JsonbProperty @field) var likes: Int                     = 0
  @(JsonbProperty @field) var ratio: Double                  = 0.0
  @(JsonbProperty @field) var tags: java.util.List[String]   = new java.util.ArrayList[String]()
  @(JsonbProperty @field) var links: java.util.List[LinkDto] = new java.util.ArrayList[LinkDto]()

class PageDto extends DTO:
  @(JsonbProperty @field) var items: java.util.List[PostDto] = new java.util.ArrayList[PostDto]()
  @(JsonbProperty @field) var total: Long                    = 0L
