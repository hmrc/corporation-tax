package uk.gov.hmrc.corporationtax.services.manageClient

import play.api.Logging
import uk.gov.hmrc.corporationtax.models.manageClient.{
  Enqueue, EnqueueClobRequest, EnqueueMessageHeaderRequest, EnqueueMessageHeaderResponse, RemoveClientStatus
}
import uk.gov.hmrc.corporationtax.services.HasClientService
import uk.gov.hmrc.corporationtax.services.manageClient.EnqueueMessageHeaderService
import uk.gov.hmrc.corporationtax.services.manageClient.EnqueueClobService
import uk.gov.hmrc.http.HeaderCarrier

import javax.inject.Inject
import scala.concurrent.{ExecutionContext, Future}

class RemoveClientByUtrService @Inject (
  getClientByUtrService: GetClientsByUtrService,
  hasClientService: HasClientService,
  enqueueMessageHeaderService: EnqueueMessageHeaderService,
  enqueueClobService: EnqueueClobService
)()(implicit ec: ExecutionContext)
    extends Logging {

  def removeClientByUtr(irAgentReference: String, credentialId: String, utr: String)(implicit
    hc: HeaderCarrier
  ): Future[RemoveClientStatus] = {
    logger.info(
      s"Calling GetClientByUtrRdsProxyConnector to retrieve AllClients: utr:$utr"
    )
    for {
      clientDetails <- getClientByUtrService.getClientByUtr(irAgentReference, credentialId, utr)
      hasClient     <- hasClientService.hasClient(utr.toLong, irAgentReference, credentialId)
    } yield
      if (clientDetails.clientCount == 1 && hasClient.status) {
        val enqueueMessageHeaderRequest: EnqueueMessageHeaderRequest = EnqueueMessageHeaderRequest(
          sender = "Portal",
          queue = "AGTAUTH",
          replyQueue = "",
          correlationId = "",
          filter = "RemoveClient"
        )

        val enqueueMessageHeaderResponse: EnqueueMessageHeaderResponse =
          enqueueMessageHeaderService.enqueueMessageHeader(enqueueMessageHeaderRequest)
        logger.info(s"Sent request to Enqueue Message to remove client: utr:$utr")

        if (enqueueMessageHeaderResponse.messageID < 0) {
          logger.error(s"Failed to remove client. messageId was less than 0. utr: $utr")
          RemoveClientStatus(false, "Failed to remove client. messageId was less than 0. utr: $utr")
        } else {
          val enqueueClobRequests: List[EnqueueClobRequest] = List(
            EnqueueClobRequest(
              messageIdIn = enqueueMessageHeaderResponse.messageID.toInt,
              sender = "Portal",
              queue = "AGTAUTH",
              replyQueue = "",
              correlationId = "",
              filter = "RemoveClient",
              key = "IRAgentID",
              clob = irAgentReference
            ),
            EnqueueClobRequest(
              messageIdIn = enqueueMessageHeaderResponse.messageID.toInt,
              sender = "Portal",
              queue = "AGTAUTH",
              replyQueue = "",
              correlationId = "",
              filter = "RemoveClient",
              key = "Service",
              clob = "CT"
            ),
            EnqueueClobRequest(
              messageIdIn = enqueueMessageHeaderResponse.messageID.toInt,
              sender = "Portal",
              queue = "AGTAUTH",
              replyQueue = "",
              correlationId = "",
              filter = "RemoveClient",
              key = "UTR",
              clob = utr
            )
          )

          for (enqueueClobRequest <- enqueueClobRequests) {
            val clobResponse = enqueueClobService.enqueueClob(enqueueClobRequest)
          }
          RemoveClientStatus(true, "Removed Client")
        }
      }
  }
  
}
