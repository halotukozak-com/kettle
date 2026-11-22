import os
import platform
import stat
import subprocess
import tempfile
import unittest
from pathlib import Path

HERE = Path(os.path.dirname(os.path.abspath(__file__)))
SCRIPT = HERE / "run_without_network.sh"
MECHANISM = "sandbox-exec" if platform.system() == "Darwin" else "unshare"


def run(*command, env=None):
    return subprocess.run([str(SCRIPT), *command], capture_output=True, text=True, timeout=120, env=env)


class RealBlockTest(unittest.TestCase):
    """Runs the real mechanism of the host; on a host that cannot block, these fail instead of skipping."""

    def test_a_successful_command_passes_after_the_self_check(self):
        result = run("true")
        self.assertEqual(result.returncode, 0, result.stdout + result.stderr)
        self.assertIn("block is effective", result.stdout)
        self.assertIn("loopback ok", result.stdout)

    def test_the_status_of_the_wrapped_command_is_passed_through(self):
        result = run("bash", "-c", "exit 7")
        self.assertEqual(result.returncode, 7, result.stdout + result.stderr)

    def test_the_wrapped_command_cannot_reach_a_public_host(self):
        probe = (
            "import socket,sys\n"
            "try:\n"
            "    socket.create_connection(('1.1.1.1', 443), timeout=5).close()\n"
            "except OSError:\n"
            "    sys.exit(0)\n"
            "sys.exit(3)\n"
        )
        result = run("python3", "-I", "-c", probe)
        self.assertEqual(result.returncode, 0, result.stdout + result.stderr)

    def test_a_command_without_arguments_is_a_usage_error(self):
        self.assertNotEqual(run().returncode, 0)


class UnavailableMechanismTest(unittest.TestCase):
    def test_a_mechanism_that_cannot_start_fails_loudly_and_never_runs_the_command(self):
        with tempfile.TemporaryDirectory() as tmp:
            fake_bin = Path(tmp) / "bin"
            fake_bin.mkdir()
            for name in ("sudo", "unshare", "sandbox-exec"):
                fake = fake_bin / name
                fake.write_text("#!/bin/sh\nexit 1\n")
                fake.chmod(fake.stat().st_mode | stat.S_IXUSR)
            marker = Path(tmp) / "ran"
            env = {**os.environ, "PATH": f"{fake_bin}{os.pathsep}{os.environ['PATH']}"}
            result = run("touch", str(marker), env=env)
            self.assertNotEqual(result.returncode, 0)
            self.assertIn(MECHANISM, result.stderr)
            self.assertFalse(marker.exists(), "the wrapped command ran without a block")


if __name__ == "__main__":
    unittest.main()
