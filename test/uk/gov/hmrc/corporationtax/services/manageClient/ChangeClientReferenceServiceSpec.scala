package uk.gov.hmrc.corporationtax.services.manageClient

import org.scalatestplus.mockito.MockitoSugar
import org.scalatest.concurrent.ScalaFutures
import uk.gov.hmrc.corporationtax.services.HasClientService

class ChangeClientReferenceServiceSpec extends AnyWordSpec with Matchers with ScalaFutures with MockitoSugar {

  private trait Fixture {
    private val cc: ControllerComponents = stubControllerComponents()
    implicit val hc: HeaderCarrier       = HeaderCarrier()
    implicit val ec: ExecutionContext    = cc.executionContext

    val mockClientsByUTRService: GetClientsByUtrService              = mock[GetClientsByUtrService]
    val mockHasClientService: HasClientService                       = mock[HasClientService]
    val mockEnqueueMessageHeaderService: EnqueueMessageHeaderService = mock[EnqueueMessageHeaderService]
    val mockEnqueueClobService: EnqueueClobService                   = mock[EnqueueClobService]

    val service = new ChangeClientReferenceService(
      mockClientsByUTRService,
      mockHasClientService,
      mockEnqueueMessageHeaderService,
      mockEnqueueClobService
    )

  }

}
