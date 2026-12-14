package com.glia.widgets.chat.domain

import com.glia.androidsdk.chat.AttachmentFile
import com.glia.androidsdk.chat.Chat
import com.glia.androidsdk.chat.ChatMessage
import com.glia.androidsdk.chat.FilesAttachment
import com.glia.androidsdk.chat.InteractionEntryIdentifiers
import com.glia.androidsdk.chat.OperatorMessage
import com.glia.androidsdk.chat.VisitorMessage
import com.glia.widgets.chat.data.GliaChatRepository
import com.glia.widgets.internal.engagement.data.LocalOperator
import com.glia.widgets.internal.engagement.domain.GetOperatorUseCase
import com.glia.widgets.internal.engagement.domain.MapOperatorUseCase
import io.reactivex.rxjava3.core.Single
import org.json.JSONObject
import org.junit.Assert.assertSame
import org.junit.Before
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import java.util.Optional
import java.util.function.Consumer

/**
 * Messages from a Web Chat Connectors (WCC) engagement reach Widgets through the same
 * `Glia.Events.CHAT_MESSAGE` stream as legacy ones, but Core builds them from interaction entries:
 * an operator message has no href, name or image (only the operator's user id), and a file entry
 * carries no text. These tests feed such messages through the real intake path.
 */
class GliaOnMessageUseCaseTest {

    private lateinit var repository: GliaChatRepository
    private lateinit var getOperatorUseCase: GetOperatorUseCase
    private lateinit var useCase: GliaOnMessageUseCase

    private val operator: LocalOperator = LocalOperator(OPERATOR_ID, "Operator", "https://image")

    @Before
    fun setUp() {
        repository = mock()
        getOperatorUseCase = mock()
        whenever(getOperatorUseCase(OPERATOR_ID)) doReturn Single.just(Optional.of(operator))
        useCase = GliaOnMessageUseCase(repository, MapOperatorUseCase(getOperatorUseCase))
    }

    @Test
    fun `WCC operator message without href or name is emitted with the operator resolved by id`() {
        val message = wccOperatorMessage(content = "Hello")
        val observer = useCase().test()

        deliver(message)

        observer.assertValueCount(1)
        val emitted = observer.values().single()
        assertSame(message, emitted.chatMessage)
        assertSame(operator, emitted.operator)
    }

    @Test
    fun `WCC file entry without text is emitted with its attachment`() {
        val attachment = wccFilesAttachment()
        val message = wccOperatorMessage(content = "", attachment = attachment)
        val observer = useCase().test()

        deliver(message)

        observer.assertValueCount(1)
        val emitted = observer.values().single()
        assertSame(attachment, emitted.chatMessage.attachment)
        assertSame(operator, emitted.operator)
    }

    @Test
    fun `WCC entry with only integrator metadata is emitted`() {
        val message = wccOperatorMessage(content = "", metadata = JSONObject().put("card", "value"))
        val observer = useCase().test()

        deliver(message)

        observer.assertValueCount(1)
    }

    @Test
    fun `WCC visitor message is emitted without an operator lookup`() {
        val message: VisitorMessage = mock {
            on { id } doReturn "visitor-entry-id"
            on { senderType } doReturn Chat.Participant.VISITOR
            on { content } doReturn "Hi"
        }
        val observer = useCase().test()

        deliver(message)

        observer.assertValueCount(1)
        assertSame(message, observer.values().single().chatMessage)
        verify(getOperatorUseCase, never()).invoke(any())
    }

    @Test
    fun `entry without text, attachment or metadata is dropped`() {
        val observer = useCase().test()

        deliver(wccOperatorMessage(content = " "))

        observer.assertNoValues()
        verify(getOperatorUseCase, never()).invoke(any())
    }

    @Test
    fun `the message listener is unregistered when the last subscriber disposes`() {
        val observer = useCase().test()
        val listener = registeredListener()

        observer.dispose()

        verify(repository).unregisterAllMessageListener(listener)
    }

    private fun deliver(message: ChatMessage) {
        registeredListener().accept(message)
    }

    private fun registeredListener(): Consumer<ChatMessage> {
        val captor = argumentCaptor<Consumer<ChatMessage>>()
        verify(repository).listenForAllMessages(captor.capture())
        return captor.firstValue
    }

    private fun wccOperatorMessage(
        content: String,
        attachment: FilesAttachment? = null,
        metadata: JSONObject? = null
    ): OperatorMessage = mock {
        on { id } doReturn "operator-entry-id"
        on { senderType } doReturn Chat.Participant.OPERATOR
        on { operatorId } doReturn OPERATOR_ID
        on { operatorHref } doReturn null
        on { operatorName } doReturn null
        on { operatorImageUrl } doReturn null
        on { this.content } doReturn content
        on { this.attachment } doReturn attachment
        on { this.metadata } doReturn metadata
    }

    private fun wccFilesAttachment(): FilesAttachment {
        val file = object : AttachmentFile {
            override val id: String = "file-id"
            override val size: Long = 1024
            override val contentType: String = "application/pdf"
            override val isDeleted: Boolean = false
            override val name: String = "plan.pdf"
            override val url: String? = null
            override val interactionEntryIdentifiers: InteractionEntryIdentifiers =
                InteractionEntryIdentifiers(entryId = "entry-id", roomId = "room-id", interactionId = "interaction-id")
        }
        return mock { on { files } doReturn arrayOf(file) }
    }

    private companion object {
        const val OPERATOR_ID: String = "operator-user-id"
    }
}
