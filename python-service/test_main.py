import unittest
from unittest.mock import patch, MagicMock
import sys
import os

# Set dummy environment variables if needed
os.environ["API_KEY"] = "dummy-api-key"

import config
import main

class TestMain(unittest.TestCase):

    @patch('requests.post')
    def test_send_to_backend_success(self, mock_post):
        # Setup mock response
        mock_response = MagicMock()
        mock_response.status_code = 200
        mock_post.return_value = mock_response

        # Execute
        result = main.send_to_backend(
            text="Hello test",
            language="en",
            confidence=0.95,
            current_meeting_id="1"
        )

        # Assert
        self.assertTrue(result)
        mock_post.assert_called_once_with(
            config.BACKEND_URL,
            json={
                "meetingId": "1",
                "text": "Hello test",
                "speaker": "Speaker 1",
                "timestamp": mock_post.call_args[1]['json']['timestamp'],
                "language": "en",
                "confidence": 0.95
            },
            headers={"X-API-Key": config.API_KEY},
            timeout=5
        )

    @patch('requests.post')
    def test_send_to_backend_failure(self, mock_post):
        # Setup mock response
        mock_response = MagicMock()
        mock_response.status_code = 400
        mock_post.return_value = mock_response

        # Execute
        result = main.send_to_backend(
            text="Hello test",
            language="en",
            confidence=0.95,
            current_meeting_id="1"
        )

        # Assert
        self.assertFalse(result)

if __name__ == '__main__':
    unittest.main()
