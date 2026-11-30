/*
 * Copyright 2026 HM Revenue & Customs
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package uk.gov.hmrc.corporationtax.connectors.manageClient

import com.github.tomakehurst.wiremock.client.WireMock.*
import org.scalatest.concurrent.{IntegrationPatience, ScalaFutures}
import org.scalatest.matchers.must.Matchers
import org.scalatest.wordspec.AnyWordSpec
import play.api.http.Status.{BAD_REQUEST, INTERNAL_SERVER_ERROR, NOT_FOUND, OK}
import play.api.libs.json.Json
import uk.gov.hmrc.corporationtax.config.AppConfig
import uk.gov.hmrc.corporationtax.itutils.ApplicationWithWiremock
import uk.gov.hmrc.corporationtax.models.manageClient.{EnqueueMessageHeaderRequest, EnqueueMessageHeaderResponse}
import uk.gov.hmrc.http.HeaderCarrier

class EnqueueMessageHeaderConnectorISpec
  extends AnyWordSpec
    with Matchers
    with ScalaFutures
    with IntegrationPatience
    with ApplicationWithWiremock {

  implicit val hc: HeaderCarrier = HeaderCarrier()

  implicit private val appConfig: AppConfig = app.injector.instanceOf[AppConfig]

  private val connector: EnqueueMessageHeaderConnector =
    app.injector.instanceOf[EnqueueMessageHeaderConnector]

  private val request = EnqueueMessageHeaderRequest(
    sender = "Portal",
    queue = "AGTAUTH",
    replyQueue = "",
    correlationId = "",
    filter = "RemoveClient"
  )

  private val response = EnqueueMessageHeaderResponse(
    messageID = 12345L
  )

  "enqueueMessageHeader" should {

    def url: String =
      s"${appConfig.rdsDatacacheProxyEndpoint}/enqueue-message-header"

    "return EnqueueMessageHeaderResponse when RDS returns OK" in {

      stubFor(
        post(urlPathEqualTo(url))
          .withRequestBody(equalToJson(Json.stringify(Json.toJson(request))))
          .willReturn(
            aResponse()
              .withStatus(OK)
              .withHeader("Content-Type", "application/json")
              .withBody(
                """{
                  |  "messageID": 12345
                  |}""".stripMargin
              )
          )
      )

      val result = connector.enqueueMessageHeader(request).futureValue

      result mustBe response
    }

    "return an exception when RDS returns INTERNAL_SERVER_ERROR" in {

      stubFor(
        post(urlPathEqualTo(url))
          .willReturn(
            aResponse()
              .withStatus(INTERNAL_SERVER_ERROR)
              .withBody("boom")
          )
      )

      val ex = intercept[Exception] {
        connector.enqueueMessageHeader(request).futureValue
      }

      ex.getMessage.toLowerCase must include("boom")
    }

    "return an exception when RDS returns BAD_REQUEST" in {

      stubFor(
        post(urlPathEqualTo(url))
          .willReturn(
            aResponse()
              .withStatus(BAD_REQUEST)
              .withBody("Invalid Request")
          )
      )

      val ex = intercept[Exception] {
        connector.enqueueMessageHeader(request).futureValue
      }

      ex.getMessage must include("Invalid Request")
    }

    "return an exception when RDS returns NOT_FOUND" in {

      stubFor(
        post(urlPathEqualTo(url))
          .willReturn(
            aResponse()
              .withStatus(NOT_FOUND)
              .withBody("Not found")
          )
      )

      val ex = intercept[Exception] {
        connector.enqueueMessageHeader(request).futureValue
      }

      ex.getMessage must include("Not found")
    }
  }
}