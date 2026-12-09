package uk.gov.hmrc.corporationtax.services.manageClient

import org.scalatestplus.mockito.MockitoSugar
import org.scalatest.concurrent.ScalaFutures
import org.scalatest.matchers.should.Matchers
import org.scalatest.wordspec.AnyWordSpec
import play.api.mvc.ControllerComponents
import play.api.test.Helpers.stubControllerComponents
import uk.gov.hmrc.corporationtax.services.HasClientService
import uk.gov.hmrc.http.HeaderCarrier

import scala.concurrent.ExecutionContext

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

  "changeClientReference" should {

    "return Right(ChangeClientReferenceResponse)" when {

    }
    "return Left(errors)" when {

      "GetClientsByUtrService returns multiple clients throws Left(ClientSizeGreaterThanOne)" in {

      }
      "The given client doesn't belong to the Agent return Left(HasNoClientErrors)" in {

      }
      "The client's UTR cannot be parsed into Long return Left(UnparsableUtrError) when " in {
      }
      "The messageId is negative throw Left(InvalidMessageStateError)" in {

      }
      "The messageId is negative and messageIdIn is not equal to messageIdOut throw Left(InvalidMessageStateError)" in {

      }
    }

    "return Exception when any of the service calls fails" in {

    }


  }

  "callHasClient" should {
    "return Left(HasNoClientErrors) if the agent doesn't have the requested Client" in new Fixture {

    }

    "should invoke EnqueueMessageHeaderService if the client belongs to the Agent" in new Fixture {

    }
    "should throw an Exception when EnqueueMessageHeaderService returns an Exception" in new Fixture {

    }
  }

  "callEnqueueMessageHeaderService" should {

    "return Left(InvalidMessageStateError) if the messageId is negative" in new Fixture {

    }

    "should invoke EnqueueClobService if the messageId is greater than zero" in new Fixture {

    }

    "should throw an Exception when EnqueueClobService returns an exception" in new Fixture {

    }

  }

  "callEnqueueClobService" should {

    "return Left(InvalidMessageStateError) If enqueueClob returns Left(InvalidMessageStateError) for PrimaryKnownFact -> utr key value pair"  in new Fixture {

    }

    "return Left(InvalidMessageStateError) Left(InvalidMessageStateError) for PrimaryKnownFact -> utr key value pair" in new Fixture {

    }

    "should throw an Exception when EnqueueClobService returns an exception" in new Fixture {

    }

  }

  "enqueueClob" should {

  }

  "constructEnqueueClobRequestObject" should {

  }

  "parseStringIntoLong" should {

  }

}
