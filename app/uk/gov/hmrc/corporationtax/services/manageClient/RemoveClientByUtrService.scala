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

package uk.gov.hmrc.corporationtax.services.manageClient
import play.api.Logging
import uk.gov.hmrc.corporationtax.models.manageClient.{
  RemoveClientResponse, EnqueueClobRequest, EnqueueMessageHeaderRequest
}
import uk.gov.hmrc.corporationtax.models.{
  RemoveClientError, RemoveClientErrors, ClientSizeGreaterThanOneError, EmptyClientError,
  HasNoClientErrors, InvalidMessageStateError, UnparsableUtrError
}
import uk.gov.hmrc.corporationtax.services.HasClientService
import uk.gov.hmrc.corporationtax.services.clientExchangeProxy.SystemException
import uk.gov.hmrc.corporationtax.utils.EmptyAndZeroConstants.{emptyString, zeroValue}
import uk.gov.hmrc.http.HeaderCarrier

import javax.inject.Inject
import scala.concurrent.{ExecutionContext, Future}



class RemoveClientByUtrService @Inject() (
                                           clientsByUTRService: GetClientsByUtrService,
                                           hasClientService: HasClientService,
                                           enqueueMessageHeaderService: EnqueueMessageHeaderService,
                                           enqueueClobService: EnqueueClobService
                                         )(implicit ec: ExecutionContext)
  extends Logging {

  private val enqueueMessageHeaderRequestObject = EnqueueMessageHeaderRequest(
    sender = "Portal",
    queue = "AGTAUTH",
    replyQueue = emptyString,
    correlationId = emptyString,
    filter = "RemoveClient"
  )

  def removeClientByUtr(
                         irAgentReference: String,
                         credentialID: String,
                         utr: String
                       )(implicit hc: HeaderCarrier): Future[Either[RemoveClientErrors, RemoveClientResponse]] =
    callGetClientsByUTR(irAgentReference, credentialID, utr).flatMap {
      case Left(error: InvalidMessageStateError) =>
        Future.failed(SystemException(s"Invalid messageId: ${error.message}"))
      case Left(error: UnparsableUtrError)       =>
        Future.failed(new IllegalStateException("UTR couldn't be parsed from GetClientsByUTR response"))
      case Left(error: RemoveClientErrors)    =>
        Future.successful(Left(error))
      case Right(response)                       =>
        logger.info("ClientReference changed successfully")
        Future.successful(Right(response))
    }

  private[manageClient] def callGetClientsByUTR(
                                                 irAgentReference: String,
                                                 credentialID: String,
                                                 utr: String
                                               )(implicit hc: HeaderCarrier): Future[Either[RemoveClientError, RemoveClientResponse]] =
    clientsByUTRService.getClientByUtr(irAgentReference, credentialID, utr).flatMap { allClientResponse =>
      if (allClientResponse.clientList.size == 1) {
        val clientUTR = allClientResponse.clientList.head.utr
        parseStringIntoLong(clientUTR) match {
          case Some(utr) =>
            logger.info(s"Invoking HasClientService")
            callHasClient(utr, irAgentReference, credentialID)
          case None      =>
            logger.error("Cannot parse the given utr into Long")
            Future.successful(Left(UnparsableUtrError("Client's Utr couldn't be parsed into Long")))
        }
      } else if (allClientResponse.clientList.isEmpty) {
        logger.error("Expected only one client but multiple clients were found")
        Future.successful(Left(EmptyClientError("Client list is empty")))
      } else {
        logger.error("Expected only one client but multiple clients were found")
        Future.successful(Left(ClientSizeGreaterThanOneError("Multiple clients found")))
      }
    }

  private[manageClient] def callHasClient(
                                           utr: Long,
                                           irAgentReference: String,
                                           credentialId: String
                                         )(implicit hc: HeaderCarrier): Future[Either[RemoveClientError, RemoveClientResponse]] =
    hasClientService.hasClient(utr, irAgentReference, credentialId).flatMap { hasClientResponse =>
      if (hasClientResponse.status) {
        logger.info(s"Invoking EnqueueMessageHeaderService")
        callEnqueueMessageHeaderService(utr.toString, irAgentReference)
      } else {
        logger.error(s"Requested client is not found")
        Future.successful(Left(HasNoClientErrors("Cannot find the requested client")))
      }
    }

  private[manageClient] def callEnqueueMessageHeaderService(utr: String, irAgentReference: String)(implicit
                                                                                                   hc: HeaderCarrier
  ): Future[Either[RemoveClientError, RemoveClientResponse]] =
    enqueueMessageHeaderService.enqueueMessageHeader(enqueueMessageHeaderRequestObject).flatMap {
      enqueueMessageHeaderResponse =>
        if (enqueueMessageHeaderResponse.messageID < zeroValue) {
          logger.error(s"Message id is negative")
          Future.successful(Left(InvalidMessageStateError("messageIdOut is negative")))
        } else {
          callEnqueueClobService(enqueueMessageHeaderResponse.messageID, irAgentReference, utr)
        }

    }

  private[manageClient] def callEnqueueClobService(
                                                    messageIdIn: Long,
                                                    irAgentReference: String,
                                                    utr: String
                                                  )(implicit hc: HeaderCarrier): Future[Either[RemoveClientError, RemoveClientResponse]] =
    logger.info("Invoking EnqueueClob service using PrimaryKnownFact key")
    enqueueClob(messageIdIn, "IRAgentID", irAgentReference).flatMap {
      case Left(error) => Future.successful(Left(error))
      case Right(_)    =>
        logger.info("Invoking EnqueueClobService using Service key")
        enqueueClob(messageIdIn, "Service", "CT").flatMap {
          case Left(error) => Future.successful(Left(error))
          case Right(_)    =>
            logger.info("Invoking EnqueueClobService using AgentOwnRef key")
            enqueueClob(messageIdIn, "UTR", utr)
        }
    }

  private[manageClient] def enqueueClob(messageIdIn: Long, key: String, value: String)(implicit
                                                                                       hc: HeaderCarrier
  ): Future[Either[RemoveClientError, RemoveClientResponse]] =
    enqueueClobService.enqueueClob(constructEnqueueClobRequestObject(messageIdIn.toInt, key, value)).map { response =>
      if (response.messageID < 0 || messageIdIn != response.messageID) {
        logger.error(s"MessageIdOut is negative or messageIdIn and messageIdOut are not equal")
        Left(InvalidMessageStateError("messageIdIn and messageIdOut are not equal or messageIdOut is negative"))
      } else {
        logger.info(s"Client Reference changed successfully")
        Right(RemoveClientResponse(changeStatus = true))
      }

    }

  private[manageClient] def constructEnqueueClobRequestObject(
                                                               messageId: Int,
                                                               requestKey: String,
                                                               requestValue: String
                                                             ): EnqueueClobRequest =
    EnqueueClobRequest(
      messageIdIn = messageId,
      sender = "Portal",
      queue = "AGTAUTH",
      replyQueue = emptyString,
      correlationId = emptyString,
      filter = "RemoveClient",
      key = requestKey,
      clob = requestValue
    )

  private[manageClient] def parseStringIntoLong(utr: String): Option[Long] =
    utr.toLongOption
}
