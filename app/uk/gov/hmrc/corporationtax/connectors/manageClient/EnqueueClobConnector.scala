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

import play.api.Logging
import play.api.libs.json.Json
import play.api.libs.ws.JsonBodyWritables.writeableOf_JsValue
import uk.gov.hmrc.corporationtax.config.AppConfig
import uk.gov.hmrc.corporationtax.models.manageClient.{Enqueue, EnqueueClobRequest}
import uk.gov.hmrc.http.HttpReads.Implicits.*
import uk.gov.hmrc.http.client.HttpClientV2
import uk.gov.hmrc.http.{HeaderCarrier, StringContextOps, UpstreamErrorResponse}

import java.net.URL
import javax.inject.Inject
import scala.concurrent.{ExecutionContext, Future}

class EnqueueClobConnector @Inject() (
  http: HttpClientV2,
  appConfig: AppConfig
)(implicit ec: ExecutionContext)
    extends Logging {

  def enqueueClob(request: EnqueueClobRequest)(implicit
    hc: HeaderCarrier
  ): Future[Enqueue] = {

    val url: URL =
      url"${appConfig.rdsDatacacheProxyFullUrl}/enqueue-clob"

    http
      .post(url)
      .withBody(Json.toJson(request))
      .execute[Enqueue]
      .recover {
        case e: UpstreamErrorResponse =>
          logger.error(
            s"Upstream error: ${request.messageIdIn} :: ${request.sender} :: ${request.queue} :: ${request.replyQueue} :: ${request.correlationId} :: ${request.filter} :: ${request.key} :: ${request.clob} - ${e.getMessage}"
          )
          throw e

        case e: Throwable =>
          logger.error(
            s"Error while enqueueing CLOB message: ${request.messageIdIn} :: ${request.sender} :: ${request.queue} :: ${request.replyQueue} :: ${request.correlationId} :: ${request.filter} :: ${request.key} :: ${request.clob} - ${e.getMessage}"
          )
          throw new RuntimeException(e.getMessage)
      }
  }
}
